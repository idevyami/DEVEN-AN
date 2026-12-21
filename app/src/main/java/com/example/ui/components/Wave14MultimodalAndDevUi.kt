package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AiImageAspectRatioOption
import com.example.models.AiImageStudioState
import com.example.models.ConsoleDocumentKind
import com.example.models.GeneratedAiImageRecord
import com.example.models.GitHubWriteOpsState
import com.example.models.PendingConsoleDocument
import com.example.models.PendingConsoleImage
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Preview strip for a PDF or Code/Text file picked via zero-permission OpenDocument SAF,
 * ready for live Gemini 4 streaming analysis in Nexus Console.
 */
@Composable
fun ConsolePendingDocumentPreviewStrip(
    pendingDocument: PendingConsoleDocument?,
    isPersian: Boolean,
    onQuickPromptSelect: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = pendingDocument != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        if (pendingDocument != null) {
            val isPdf = pendingDocument.kind == ConsoleDocumentKind.PDF
            val accent = if (isPdf) VoidemDanger else VoidemNeonCyan
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("console_pending_doc_strip")
            ) {
                Column(
                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Code,
                                contentDescription = if (isPdf) "PDF Document" else "Code Document",
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pendingDocument.fileName,
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isPersian) {
                                    "${pendingDocument.kind.badgeFa} • ${pendingDocument.estimatedKb}KB • آماده تحلیل زنده Gemini 4"
                                } else {
                                    "${pendingDocument.kind.badgeEn} • ${pendingDocument.estimatedKb}KB • Ready for Live Gemini 4"
                                },
                                color = accent,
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
                                .testTag("console_clear_doc_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isPersian) "حذف فایل پیوست‌شده" else "Remove attached file",
                                tint = VoidemSecondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    val presets = if (isPdf) {
                        if (isPersian) {
                            listOf("خلاصه اجرایی PDF و نکات کلیدی", "استخراج کارها و تصمیم‌های مهم")
                        } else {
                            listOf("Executive summary & key takeaways", "Extract action items & decisions")
                        }
                    } else {
                        if (isPersian) {
                            listOf("بررسی باگ‌ها، امنیت و پیشنهاد ریفکتور", "توضیح معماری و منطق این فایل")
                        } else {
                            listOf("Audit bugs, security & refactor ideas", "Explain architecture & logic")
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        items(presets, key = { it }) { preset ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = accent.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onQuickPromptSelect(preset) }
                            ) {
                                Text(
                                    text = preset,
                                    color = VoidemPrimaryText,
                                    fontSize = 10.5.sp,
                                    fontFamily = AppFontFamily,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Live AI Image Generation & Editing Studio Card (`gemini-nano-banana-2.1` via Firebase AI Logic).
 * Strict mock ban: renders animated shimmer during generation and explicit error banner on failure.
 */
@Composable
fun Wave14AiImageStudioCard(
    studioState: AiImageStudioState,
    pendingConsoleImage: PendingConsoleImage?,
    isPersian: Boolean,
    onPromptChange: (String) -> Unit,
    onSelectAspectRatio: (AiImageAspectRatioOption) -> Unit,
    onGenerate: () -> Unit,
    onEditAttachedPhoto: () -> Unit,
    onCancel: () -> Unit,
    onShareImage: (GeneratedAiImageRecord) -> Unit,
    onAttachForEdit: (GeneratedAiImageRecord) -> Unit,
    onSelectHistoryRecord: (GeneratedAiImageRecord) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPreviewRecord by remember(studioState.latestImage?.id) {
        mutableStateOf(studioState.latestImage)
    }
    val displayRecord = selectedPreviewRecord ?: studioState.latestImage

    VoidemPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wave14_ai_image_studio_card"),
        accentColor = VoidemSecondaryAccent
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VoidemSecondaryAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Brush,
                            contentDescription = if (isPersian) "استودیو تولید تصویر هوشمند" else "AI Image Studio",
                            tint = VoidemSecondaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isPersian) "استودیو تولید و ویرایش تصویر هوشمند" else "Live AI Image Studio",
                            color = VoidemPrimaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "GEMINI NANO BANANA 2.1 • LIVE IMAGE GEN",
                            color = VoidemSecondaryAccent,
                            fontSize = 9.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
                VoidemBadge(
                    text = studioState.selectedAspectRatio.label,
                    color = VoidemSecondaryAccent
                )
            }

            OutlinedTextField(
                value = studioState.promptInput,
                onValueChange = onPromptChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_image_prompt_input"),
                placeholder = {
                    Text(
                        text = if (isPersian) {
                            "توصیف تصویر یا دستور ویرایش (مثلاً: معماری مینیمال آینده‌نگر با نور فیروزه‌ای)..."
                        } else {
                            "Describe an image or edit instruction (e.g., futuristic studio workspace, cyan neon)..."
                        },
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(12.dp)
            )

            // Aspect ratio selector chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(AiImageAspectRatioOption.entries, key = { it.name }) { opt ->
                    val selected = studioState.selectedAspectRatio == opt
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectAspectRatio(opt) }
                            .testTag("ai_image_ratio_${opt.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) VoidemSecondaryAccent.copy(alpha = 0.2f) else VoidemSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) VoidemSecondaryAccent else VoidemBorderSubtle
                        )
                    ) {
                        Text(
                            text = if (isPersian) opt.titleFa else opt.titleEn,
                            color = if (selected) VoidemSecondaryAccent else VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Action row: Generate or Cancel + optional Edit Attached Photo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (studioState.isGenerating) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_image_cancel_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VoidemDanger)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = if (isPersian) "لغو تولید تصویر" else "Cancel generation",
                            tint = VoidemDanger,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) "لغو تولید تصویر" else "Cancel Generation",
                            color = VoidemDanger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                } else {
                    Button(
                        onClick = onGenerate,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ai_image_generate_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemSecondaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) "تولید تصویر زنده" else "Generate Image",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                    if (pendingConsoleImage != null) {
                        OutlinedButton(
                            onClick = onEditAttachedPhoto,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_image_edit_photo_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VoidemNeonCyan)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = VoidemNeonCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isPersian) "ویرایش عکس پیوست" else "Edit Photo",
                                color = VoidemNeonCyan,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Animated Shimmer Placeholder while generating
            if (studioState.isGenerating) {
                val shimmerTransition = rememberInfiniteTransition(label = "ai_image_shimmer")
                val shimmerAlpha by shimmerTransition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 0.7f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(900, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "ai_image_shimmer_alpha"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    VoidemSurfaceElevated,
                                    VoidemSecondaryAccent.copy(alpha = shimmerAlpha * 0.35f),
                                    VoidemNeonCyan.copy(alpha = shimmerAlpha * 0.25f)
                                )
                            )
                        )
                        .border(1.dp, VoidemSecondaryAccent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .testTag("ai_image_loading_box"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = VoidemSecondaryAccent,
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = studioState.statusMessage ?: if (isPersian) {
                                "در حال خلق تصویر با Gemini..."
                            } else {
                                "Generating image with Gemini..."
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }

            // Explicit Real Error Banner (Zero Silent Mock Fallback)
            if (!studioState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_image_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = if (isPersian) "خطای تصویر" else "Image error",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = studioState.errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissError
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isPersian) "بستن" else "Dismiss",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Generated Image Result Preview + Share & Attach-for-Edit controls
            if (displayRecord != null && !studioState.isGenerating) {
                val imgBmp = remember(displayRecord.bitmap) { displayRecord.bitmap.asImageBitmap() }
                val ratioFloat = when (displayRecord.aspectRatio) {
                    AiImageAspectRatioOption.SQUARE_1_1 -> 1f
                    AiImageAspectRatioOption.LANDSCAPE_16_9 -> 16f / 9f
                    AiImageAspectRatioOption.PORTRAIT_9_16 -> 3f / 4f
                    AiImageAspectRatioOption.CLASSIC_4_3 -> 4f / 3f
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VoidemBackground)
                        .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(14.dp))
                        .padding(10.dp)
                        .testTag("ai_image_result_preview"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        bitmap = imgBmp,
                        contentDescription = displayRecord.prompt,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .aspectRatio(ratioFloat)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = displayRecord.prompt,
                        color = VoidemPrimaryText,
                        fontSize = 11.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = "${displayRecord.modelUsed} • ${displayRecord.aspectRatio.label} • ${displayRecord.latencyMs}ms",
                        color = VoidemMutedText,
                        fontSize = 9.5.sp,
                        fontFamily = MonoFontFamily
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onShareImage(displayRecord) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_image_share_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemPrimaryAccent)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isPersian) "اشتراک / ذخیره" else "Share / Save",
                                color = VoidemPrimaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                        OutlinedButton(
                            onClick = { onAttachForEdit(displayRecord) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_image_attach_console_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VoidemNeonCyan)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = VoidemNeonCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isPersian) "پیوست برای ویرایش" else "Attach to Edit",
                                color = VoidemNeonCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Recent session image history strip
            if (studioState.history.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(studioState.history, key = { it.id }) { rec ->
                        val thumb = remember(rec.bitmap) { rec.bitmap.asImageBitmap() }
                        val isSelected = displayRecord?.id == rec.id
                        Image(
                            bitmap = thumb,
                            contentDescription = rec.prompt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) VoidemSecondaryAccent else VoidemBorderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedPreviewRecord = rec
                                    onSelectHistoryRecord(rec)
                                }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Live GitHub REST API v3 Issue & Pull Request creation studio (RAM-only PAT session).
 */
@Composable
fun Wave14GitHubLiveWriteOpsSection(
    writeState: GitHubWriteOpsState,
    repoSlug: String,
    defaultBranch: String,
    isPersian: Boolean,
    onLoadBranches: (String) -> Unit,
    onCreateIssue: (repo: String, title: String, body: String, labelsCsv: String) -> Unit,
    onCreatePullRequest: (repo: String, title: String, body: String, head: String, base: String, isDraft: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Issue, 1 = Pull Request
    var issueTitle by remember { mutableStateOf("") }
    var issueBody by remember { mutableStateOf("") }
    var issueLabels by remember { mutableStateOf("enhancement") }
    var prTitle by remember { mutableStateOf("") }
    var prBody by remember { mutableStateOf("") }
    var prHeadBranch by remember { mutableStateOf("feature/deven-update") }
    var prBaseBranch by remember(defaultBranch) { mutableStateOf(defaultBranch.ifBlank { "main" }) }
    var prIsDraft by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(VoidemSurfaceElevated, RoundedCornerShape(12.dp))
            .border(1.dp, VoidemSuccess.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("wave14_github_write_ops_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPersian) "ثبت واقعی Issue و Pull Request روی GitHub" else "Live GitHub Issue & PR Creator",
                    color = VoidemPrimaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
                Text(
                    text = "GITHUB REST API v3 • POST /issues & /pulls",
                    color = VoidemSuccess,
                    fontSize = 8.5.sp,
                    fontFamily = MonoFontFamily
                )
            }
            OutlinedButton(
                onClick = { onLoadBranches(repoSlug) },
                enabled = !writeState.isLoadingBranches,
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .testTag("github_load_branches_button"),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.55f))
            ) {
                if (writeState.isLoadingBranches) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VoidemNeonCyan)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = VoidemNeonCyan, modifier = Modifier.size(14.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isPersian) "شاخه‌ها" else "Branches",
                    color = VoidemNeonCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }
        }

        if (writeState.branches.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(writeState.branches, key = { it }) { br ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (br == prHeadBranch || br == prBaseBranch) {
                            VoidemNeonCyan.copy(alpha = 0.18f)
                        } else {
                            VoidemSurface
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (br == "main" || br == "master") {
                                    prBaseBranch = br
                                } else {
                                    prHeadBranch = br
                                }
                            }
                    ) {
                        Text(
                            text = br,
                            color = VoidemPrimaryText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Segmented Issue / PR Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                0 to (if (isPersian) "ساخت Issue زنده" else "Create Issue"),
                1 to (if (isPersian) "ساخت Pull Request زنده" else "Create Pull Request")
            ).forEach { (idx, label) ->
                val selected = activeTab == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { activeTab = idx }
                        .testTag(if (idx == 0) "github_write_tab_issue" else "github_write_tab_pr"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) VoidemSuccess.copy(alpha = 0.2f) else VoidemSurface,
                    border = BorderStroke(1.dp, if (selected) VoidemSuccess else VoidemBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        Text(
                            text = label,
                            color = if (selected) VoidemSuccess else VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (activeTab == 0) {
            OutlinedTextField(
                value = issueTitle,
                onValueChange = { issueTitle = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_issue_title_input"),
                placeholder = { Text(if (isPersian) "عنوان Issue..." else "Issue title...", fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )
            OutlinedTextField(
                value = issueBody,
                onValueChange = { issueBody = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_issue_body_input"),
                placeholder = { Text(if (isPersian) "توضیحات Markdown (اختیاری)..." else "Markdown description (optional)...", fontSize = 11.sp) },
                maxLines = 3,
                shape = RoundedCornerShape(10.dp)
            )
            OutlinedTextField(
                value = issueLabels,
                onValueChange = { issueLabels = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_issue_labels_input"),
                placeholder = { Text(if (isPersian) "برچسب‌ها با ویرگول (مثلاً: bug, enhancement)" else "Comma-separated labels (e.g. bug, ui)", fontSize = 10.sp) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )
            Button(
                onClick = { onCreateIssue(repoSlug, issueTitle, issueBody, issueLabels) },
                enabled = !writeState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("github_submit_issue_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VoidemSuccess, contentColor = VoidemOnAccent)
            ) {
                if (writeState.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VoidemOnAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isPersian) "ثبت واقعی Issue روی GitHub" else "Create Live GitHub Issue",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }
        } else {
            OutlinedTextField(
                value = prTitle,
                onValueChange = { prTitle = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_pr_title_input"),
                placeholder = { Text(if (isPersian) "عنوان Pull Request..." else "Pull Request title...", fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = prHeadBranch,
                    onValueChange = { prHeadBranch = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_pr_head_input"),
                    label = { Text("Head", fontSize = 10.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = prBaseBranch,
                    onValueChange = { prBaseBranch = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_pr_base_input"),
                    label = { Text("Base", fontSize = 10.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }
            OutlinedTextField(
                value = prBody,
                onValueChange = { prBody = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_pr_body_input"),
                placeholder = { Text(if (isPersian) "شرح تغییرات PR..." else "PR summary...", fontSize = 11.sp) },
                maxLines = 3,
                shape = RoundedCornerShape(10.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPersian) "ارسال به صورت پیش‌نویس (Draft PR)" else "Create as Draft PR",
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    fontFamily = AppFontFamily
                )
                Switch(
                    checked = prIsDraft,
                    onCheckedChange = { prIsDraft = it },
                    modifier = Modifier.testTag("github_pr_draft_switch")
                )
            }
            Button(
                onClick = { onCreatePullRequest(repoSlug, prTitle, prBody, prHeadBranch, prBaseBranch, prIsDraft) },
                enabled = !writeState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("create_github_pr_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VoidemSuccess, contentColor = VoidemOnAccent)
            ) {
                if (writeState.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VoidemOnAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isPersian) "ارسال واقعی Pull Request به GitHub" else "Create Live GitHub Pull Request",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
            }
        }

        if (!writeState.lastError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_write_error_banner")
            ) {
                Text(
                    text = writeState.lastError,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 10.5.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.padding(9.dp)
                )
            }
        }

        if (!writeState.lastSuccessSummary.isNullOrBlank()) {
            Text(
                text = writeState.lastSuccessSummary,
                color = VoidemSuccess,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = AppFontFamily
            )
        }

        if (writeState.createdArtifacts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                writeState.createdArtifacts.take(5).forEach { art ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurface,
                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                com.example.nativeops.DevenSafeExternalActions.openWebUrlSafely(
                                    context = context,
                                    rawUrl = art.htmlUrl,
                                    isPersian = isPersian
                                )
                            }
                            .testTag("github_created_artifact_card_${art.number}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VoidemBadge(
                                text = "${art.kind} #${art.number}",
                                color = if (art.kind == "PR") VoidemNeonCyan else VoidemSuccess
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = art.title,
                                    color = VoidemPrimaryText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${art.repoSlug} • ${art.stateLabel}",
                                    color = VoidemMutedText,
                                    fontSize = 9.5.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = if (isPersian) "باز کردن در GitHub" else "Open on GitHub",
                                tint = VoidemPrimaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
