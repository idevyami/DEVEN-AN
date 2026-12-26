package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.AppScreen
import com.example.models.CouncilDeliberationMode
import com.example.models.CouncilExecutionMethod
import com.example.models.CouncilPhaseStep
import com.example.models.MainUiState
import com.example.models.TaskStreamStatus
import com.example.nativeops.DocumentExportFormat
import com.example.ui.components.AutoPipelineStatusStrip
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.LiveGeminiBadge
import com.example.ui.components.SimulationOriginBadge
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemSectionHeader
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

@Composable
internal fun CouncilDeliberationTab(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean,
    topicInput: String,
    onTopicInputChange: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("multi_app_council_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Gemini 4 status header + Auto-Pipeline strip (decluttered from legacy simulation banner)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val councilActive = state.councilPhases.any {
                    it.status == TaskStreamStatus.RUNNING || it.status == TaskStreamStatus.STREAMING
                }
                LiveGeminiBadge(
                    isPersian = isPersian,
                    isStreaming = councilActive,
                    usedFallback = livePipelineState.lastAiUsedFallback,
                    testTag = "council_live_gemini_badge"
                )
                Text(
                    text = if (isPersian) "موتور هم‌فکری زنده با حافظه خزانه" else "Live Council • Shared Vault Grounded",
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        item {
            AutoPipelineStatusStrip(
                pipelineState = livePipelineState,
                isPersian = isPersian,
                onToggleAutoSync = { viewModel.toggleAutoPipelineSync(it) }
            )
        }

        livePipelineState.councilAiError?.let { errMsg ->
            item {
                LiveErrorStrip(
                    message = errMsg,
                    testTag = "council_ai_error_banner"
                )
            }
        }

        // Council Configuration Panel: Deliberation Mode & Execution Mechanism
        item {
            VoidemPanel(
                modifier = Modifier.fillMaxWidth(),
                accentColor = VoidemPrimaryAccent
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) {
                                "الگوی هم‌فکری شورا (${state.installedAiApps.count { it.isEnabledInCouncil }} اپ فعال)"
                            } else {
                                "Council Deliberation Mode (${state.installedAiApps.count { it.isEnabledInCouncil }} Active)"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.weight(1f)
                        )
                        LiveGeminiBadge(
                            isPersian = isPersian,
                            isStreaming = state.councilPhases.any {
                                it.status == TaskStreamStatus.RUNNING || it.status == TaskStreamStatus.STREAMING
                            },
                            usedFallback = livePipelineState.lastAiUsedFallback,
                            testTag = "council_mode_live_badge"
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CouncilDeliberationMode.entries, key = { it.name }) { mode ->
                            val selected = state.councilDeliberationMode == mode
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectCouncilDeliberationMode(mode)
                                    }
                                    .testTag("council_mode_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) VoidemPrimaryAccent else VoidemSurfaceElevated
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = if (isPersian) mode.titleFa else mode.titleEn,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily,
                                        color = if (selected) VoidemOnAccent else VoidemPrimaryText
                                    )
                                    Text(
                                        text = if (isPersian) "${mode.phasesCount} مرحله" else "${mode.phasesCount} Phases",
                                        fontSize = 10.sp,
                                        fontFamily = AppFontFamily,
                                        color = if (selected) VoidemOnAccent.copy(alpha = 0.85f) else VoidemMutedText
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (isPersian) {
                            "روش اجرا روی گوشی"
                        } else {
                            "Execution Mechanism on Device"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CouncilExecutionMethod.entries, key = { it.name }) { method ->
                            val selected = state.councilExecutionMethod == method
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectCouncilExecutionMethod(method)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) VoidemSecondaryAccent else VoidemSurfaceElevated
                            ) {
                                Text(
                                    text = if (isPersian) method.titleFa else method.titleEn,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = AppFontFamily,
                                    color = if (selected) VoidemOnAccent else VoidemPrimaryText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (isPersian) "پرسش‌های آماده" else "Quick Sample Questions",
                        color = VoidemSecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val sampleQuestions = remember(isPersian) {
                        listOf(
                            if (isPersian) "معماری بهینه و مقیاس‌پذیر برای این پروژه چیست؟" else "What is the optimal scalable architecture for this project?",
                            if (isPersian) "نقاط ضعف امنیتی و گلوگاه‌های عملکردی کد فعلی را نقد کنید" else "Critique security vulnerabilities and performance bottlenecks",
                            if (isPersian) "بهترین استراتژی UI/UX برای ساده‌سازی تجربه کاربری چیست؟" else "What is the best UI/UX strategy to simplify user onboarding?"
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sampleQuestions, key = { it }) { sample ->
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTopicInputChange(sample)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = VoidemSurfaceElevated
                            ) {
                                Text(
                                    text = sample,
                                    color = VoidemPrimaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = onTopicInputChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("council_topic_input"),
                        shape = RoundedCornerShape(14.dp),
                        placeholder = {
                            Text(
                                text = if (isPersian) {
                                    "مسئله یا پرسش خود را برای هم‌فکری شورا بنویسید..."
                                } else {
                                    "Enter your question for multi-app deliberation..."
                                },
                                fontSize = 12.sp,
                                color = VoidemMutedText,
                                fontFamily = AppFontFamily
                            )
                        },
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.executeMultiAppCouncilDeliberation(topicInput)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("run_multi_app_council_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPersian) {
                                    "شروع هم‌فکری (${state.councilDeliberationMode.phasesCount} مرحله)"
                                } else {
                                    "Start Council (${state.councilDeliberationMode.phasesCount} Phases)"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                fontFamily = AppFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = {
                                viewModel.ingestClipboardResponseIntoCouncil()
                            },
                            modifier = Modifier.height(48.dp),
                            color = VoidemSurfaceElevated,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = if (isPersian) "دریافت پاسخ از کلیپ‌بورد" else "Ingest Clipboard Response",
                                    tint = VoidemSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isPersian) "کلیپ‌بورد" else "Paste",
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }

        // Final Unified Multi-App Council Synthesis & Verdict
        if (state.councilUnifiedVerdict.isNotBlank()) {
            item {
                VoidemPanel(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = VoidemSuccess
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        VoidemSectionHeader(
                            title = if (isPersian) {
                                "پاسخ نهایی و جمع‌بندی واحد شورا"
                            } else {
                                "UNIFIED MULTI-APP COUNCIL VERDICT & SYNTHESIS"
                            },
                            icon = Icons.Default.AutoAwesome,
                            badgeText = "READY",
                            accentColor = VoidemSuccess
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VoidemSurfaceElevated)
                                .border(1.dp, VoidemSuccess.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = state.councilUnifiedVerdict,
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                lineHeight = 19.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    clipboard.setText(AnnotatedString(state.councilUnifiedVerdict))
                                    viewModel.notifyBanner(
                                        if (isPersian) "قطعنامه شورا در کلیپ‌بورد کپی شد." else "Council verdict copied."
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = VoidemSurfaceElevated
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = if (isPersian) "کپی پاسخ" else "Copy",
                                        tint = VoidemPrimaryAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isPersian) "کپی" else "Copy",
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = AppFontFamily,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    viewModel.shareTextToSystemApps(
                                        context = context,
                                        title = if (isPersian) "نتیجه شورای DEVEN" else "DEVEN Council Verdict",
                                        content = state.councilUnifiedVerdict
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("share_council_verdict_button"),
                                shape = RoundedCornerShape(12.dp),
                                color = VoidemSurfaceElevated
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = if (isPersian) "اشتراک‌گذاری" else "Share",
                                        tint = VoidemSuccess,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isPersian) "اشتراک" else "Share",
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = AppFontFamily,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    viewModel.compileNewPromptArtifact(state.councilUnifiedVerdict)
                                    viewModel.selectScreen(AppScreen.PROMPT_MCP_STUDIO)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = VoidemSecondaryAccent.copy(alpha = 0.16f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isPersian) "پرامپت‌ساز" else "Prompt",
                                        color = VoidemSecondaryAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily,
                                        maxLines = 1
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.addCustomObsidianNote(
                                        title = "Council-Verdict-${System.currentTimeMillis() % 1000}",
                                        body = state.councilUnifiedVerdict,
                                        rawTags = "#deven/council #multi-app #synthesis"
                                    )
                                    viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                border = BorderStroke(1.dp, VoidemWarning)
                            ) {
                                Text(
                                    text = if (isPersian) "ذخیره در یادداشت‌ها" else "Save to Notes",
                                    color = VoidemWarning,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.convertCouncilVerdictToProjectAction("TASKS")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("convert_verdict_tasks_button"),
                                border = BorderStroke(1.dp, VoidemNeonCyan)
                            ) {
                                Text(
                                    text = if (isPersian) "تبدیل به تسک‌های پروژه" else "Convert to Project Tasks",
                                    color = VoidemNeonCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.convertCouncilVerdictToProjectAction("WORKFLOW_NODE")
                                    viewModel.selectScreen(AppScreen.WORKFLOWS)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("convert_verdict_workflow_button"),
                                border = BorderStroke(1.dp, VoidemSuccess)
                            ) {
                                Text(
                                    text = if (isPersian) "افزودن به گراف گردش‌کار" else "Add as Workflow Node",
                                    color = VoidemSuccess,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.relayOutputToRecordedSkill(
                                    title = if (isPersian) "مهارت برگرفته از شورا" else "Council Verdict Skill",
                                    rawOutput = state.councilUnifiedVerdict,
                                    sourceTag = "AI_COUNCIL"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("convert_verdict_skill_button"),
                            border = BorderStroke(1.dp, VoidemPrimaryAccent)
                        ) {
                            Text(
                                text = if (isPersian) "تبدیل مستقیم به مهارت قابل اجرا در استودیو" else "Convert Verdict to Runnable Skill Studio",
                                color = VoidemPrimaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.exportCouncilVerdictDocument(
                                        context = context,
                                        format = DocumentExportFormat.PDF
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("council_export_pdf_button"),
                                border = BorderStroke(1.dp, VoidemPrimaryAccent)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "خروجی PDF" else "Export PDF",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.exportCouncilVerdictDocument(
                                        context = context,
                                        format = DocumentExportFormat.MARKDOWN
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("council_export_md_button"),
                                border = BorderStroke(1.dp, VoidemNeonCyan)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = VoidemNeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "خروجی Markdown" else "Export Markdown",
                                    color = VoidemNeonCyan,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Phase Steps
        items(state.councilPhases, key = { it.phaseNumber }) { step ->
            CouncilPhaseStepCard(
                step = step,
                isPersian = isPersian,
                onLaunchAppOnPhone = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.launchAppForCouncilPhase(context, step.phaseNumber)
                },
                onCycleAssignedApp = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.cyclePhaseAssignedApp(step.phaseNumber)
                }
            )
        }

        // Advanced Autopilot & Specialist Matrix
        item {
            VoidemExpandableProSection(
                titleFa = "کنترلر خودکار نوبتی و تنظیمات پیشرفته متخصصان شورا",
                titleEn = "Sequential Autopilot & Specialist Role Matrix",
                isPersian = isPersian,
                badgeText = "ROUND ${state.boundedCouncilConfig.currentRound}/${state.boundedCouncilConfig.maxDiscussionRounds}",
                accentColor = VoidemNeonCyan
            ) {
                val autopilot = state.sequentialAutopilotState
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sequential_autopilot_panel"),
                    accentColor = if (autopilot.isRunning) VoidemSuccess else VoidemNeonCyan
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) {
                                        "کنترلر نوبتی خودکار اپ‌های گوشی و تشخیص هوشمند پایداری پاسخ"
                                    } else {
                                        "Sequential Device-App Autopilot & Smart Stability Detector"
                                    },
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (isPersian) autopilot.statusMessageFa else autopilot.statusMessageEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp
                                )
                            }

                            if (L.isAdvancedProMode) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = VoidemNeonCyan.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, VoidemNeonCyan)
                                ) {
                                    Text(
                                        text = autopilot.correlationId,
                                        color = VoidemNeonCyan,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "برنامه هدف: ${autopilot.activeAppName} (گام ${autopilot.currentPhaseIndex} از ${autopilot.totalPhases})"
                                } else {
                                    "Target: ${autopilot.activeAppName} (${autopilot.currentPhaseIndex}/${autopilot.totalPhases})"
                                },
                                color = VoidemPrimaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            if (L.isAdvancedProMode) {
                                Text(
                                    text = "Stream: ${autopilot.streamedCharCount} chars • Busy: ${autopilot.busyIndicatorDetected}",
                                    color = VoidemSuccess,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { autopilot.stabilityWindowProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = VoidemSuccess,
                            trackColor = VoidemBorderSubtle
                        )

                        livePipelineState.autopilotLiveError?.let { errMsg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            LiveErrorStrip(
                                message = errMsg,
                                testTag = "autopilot_live_error_banner"
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.startSequentialAppAutopilot(context)
                                },
                                modifier = Modifier
                                    .weight(1.2f)
                                    .heightIn(min = 48.dp)
                                    .testTag("start_sequential_autopilot_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSuccess,
                                    contentColor = VoidemOnAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "شروع صف نوبتی خودکار" else "Start Autopilot",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.togglePauseSequentialAutopilot() },
                                modifier = Modifier
                                    .weight(0.8f)
                                    .heightIn(min = 48.dp),
                                border = BorderStroke(1.dp, VoidemWarning),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (autopilot.isPaused) {
                                        if (isPersian) "ادامه" else "Resume"
                                    } else {
                                        if (isPersian) "توقف" else "Pause"
                                    },
                                    color = VoidemWarning,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.forceExtractCurrentAutopilotStep() },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "استخراج فوری" else "Force Extract",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.skipCurrentAutopilotStep() },
                                modifier = Modifier
                                    .weight(0.7f)
                                    .heightIn(min = 48.dp),
                                border = BorderStroke(1.dp, VoidemSecondaryAccent),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "رد مرحله" else "Skip",
                                    color = VoidemSecondaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val boundedCfg = state.boundedCouncilConfig
                VoidemPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("decoupled_specialists_panel"),
                    accentColor = if (boundedCfg.singleProviderDisclosureActive) VoidemWarning else VoidemSecondaryAccent
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) {
                                        "ماتریس متخصصان مستقل از ارائه‌دهنده و سقف دور مناظره"
                                    } else {
                                        "Decoupled AI Specialists & Bounded Discussion Rounds"
                                    },
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Round ${boundedCfg.currentRound}/${boundedCfg.maxDiscussionRounds} • Active Providers: ${boundedCfg.activeProviderCount}",
                                    color = VoidemNeonCyan,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            if (state.isDeveloperDiagnosticsEnabled) {
                                SimulationOriginBadge(
                                    isPersian = isPersian,
                                    labelOverride = if (isPersian) "تست کنترل‌شده" else "TEST MODE",
                                    testTag = "sim_badge_single_provider_test"
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.advanceBoundedCouncilDebateRound() },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("advance_council_round_button"),
                                border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "دور بعدی +" else "Next Round +",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (state.isDeveloperDiagnosticsEnabled) {
                                OutlinedButton(
                                    onClick = { viewModel.forceSingleProviderModeForDisclosureTest() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("single_provider_test_button"),
                                    border = BorderStroke(1.dp, VoidemWarning),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "تست تک‌مدلی" else "1-Provider Mode",
                                        color = VoidemWarning,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("single_provider_disclosure_banner"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (boundedCfg.singleProviderDisclosureActive) {
                                VoidemWarning.copy(alpha = 0.16f)
                            } else {
                                VoidemSuccess.copy(alpha = 0.12f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (boundedCfg.singleProviderDisclosureActive) VoidemWarning else VoidemSuccess
                            )
                        ) {
                            Text(
                                text = if (isPersian) boundedCfg.disclosureMessageFa else boundedCfg.disclosureMessageEn,
                                color = if (boundedCfg.singleProviderDisclosureActive) VoidemWarning else VoidemSuccess,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        state.specialistProfiles.forEach { spec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(VoidemSurfaceElevated, RoundedCornerShape(8.dp))
                                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${if (isPersian) spec.role.titleFa else spec.role.titleEn} (${spec.role.badge})",
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Provider: ${spec.assignedProviderName} • ${spec.assignedModelName}",
                                        color = VoidemSecondaryText,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                OutlinedButton(
                                    onClick = { viewModel.cycleSpecialistAssignedProvider(spec.id) },
                                    modifier = Modifier.testTag("cycle_spec_provider_${spec.id}"),
                                    border = BorderStroke(1.dp, VoidemSecondaryAccent),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (isPersian) "تغییر ارائه‌دهنده ↻" else "Switch Provider ↻",
                                        color = VoidemSecondaryAccent,
                                        fontSize = 9.sp,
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

@Composable
internal fun CouncilPhaseStepCard(
    step: CouncilPhaseStep,
    isPersian: Boolean,
    onLaunchAppOnPhone: () -> Unit,
    onCycleAssignedApp: () -> Unit
) {
    val statusColor = when (step.status) {
        TaskStreamStatus.COMPLETED -> VoidemSuccess
        TaskStreamStatus.RUNNING, TaskStreamStatus.STREAMING -> VoidemPrimaryAccent
        TaskStreamStatus.QUEUED -> VoidemWarning
        else -> VoidemMutedText
    }

    VoidemPanel(
        modifier = Modifier.fillMaxWidth(),
        accentColor = statusColor
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) {
                            "مرحله ${step.phaseNumber}: ${step.titleFa}"
                        } else {
                            "Phase ${step.phaseNumber}: ${step.titleEn}"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${step.assignedAppName} • ${if (isPersian) step.assignedRole.titleFa else step.assignedRole.titleEn}",
                        color = VoidemPrimaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(
                        text = step.executionSourceBadge,
                        color = statusColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(VoidemSurfaceElevated)
                    .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = step.extractedResponse,
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCycleAssignedApp() },
                    shape = RoundedCornerShape(8.dp),
                    color = VoidemSecondaryAccent.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (isPersian) "تغییر اپ: ${step.assignedAppName} ↻" else "Switch App: ${step.assignedAppName} ↻",
                        color = VoidemPrimaryText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                    )
                }

                Button(
                    onClick = onLaunchAppOnPhone,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent.copy(alpha = 0.2f),
                        contentColor = VoidemPrimaryAccent
                    ),
                    border = BorderStroke(1.dp, VoidemPrimaryAccent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Launch,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "اجرا در اپ ${step.assignedAppName}" else "Launch ${step.assignedAppName}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
