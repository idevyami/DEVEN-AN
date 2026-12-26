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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DevenPersistenceManager
import com.example.models.AppScreen
import com.example.models.ExternalAgentTarget
import com.example.models.MainUiState
import com.example.ui.components.ForgeLiveGeminiEngineerCard
import com.example.ui.components.VoidemExpandableProSection
import com.example.ui.components.VoidemPanel
import com.example.ui.components.VoidemSectionHeader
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
internal fun ForgePromptStudioTab(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean,
    isPro: Boolean
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    var promptDirectiveInput by remember { mutableStateOf("") }

    val activePrompt = state.compiledPrompts.firstOrNull { it.id == state.activePromptArtifactId }
        ?: state.compiledPrompts.firstOrNull()

    val quickPromptTemplates = remember(isPersian) {
        if (isPersian) {
            listOf(
                "طراحی معماری کلاینت اندروید با Jetpack Compose" to "طراحی معماری ماژولار اپلیکیشن اندروید با Jetpack Compose، مدیریت وضعیت واکنشی و پشتیبانی آفلاین",
                "بازبینی کد و رفع گلوگاه‌های عملکردی" to "ممیزی کامل کدهای فعلی، شناسایی گلوگاه‌های رندرینگ و ارائه برنامه اصلاحی گام‌به‌گام",
                "ساخت مستندات فنی و نقشه راه پروژه" to "تولید مستندات معماری، دیاگرام جریان داده و چک‌لیست اجرایی فازهای توسعه"
            )
        } else {
            listOf(
                "Clean Android Compose Architecture" to "Design a modular Android architecture with Jetpack Compose, reactive state flow, and offline resilience",
                "Code Audit & Performance Tuning" to "Audit current codebase for performance bottlenecks, state leaks, and provide a step-by-step refactoring plan",
                "Technical Spec & Roadmap" to "Generate a comprehensive technical specification, data flow architecture, and phased implementation checklist"
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("forge_prompt_studio_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoidemSectionHeader(
                title = if (isPersian) "تبدیل ایده به پرامپت حرفه‌ای" else "MULTI-AGENT PROMPT COMPILER",
                icon = Icons.Default.AutoAwesome,
                badgeText = state.selectedTargetAgent.badge,
                accentColor = VoidemSecondaryAccent
            )
        }

        item {
            ForgeLiveGeminiEngineerCard(
                viewModel = viewModel,
                pipelineState = livePipelineState,
                currentDirective = promptDirectiveInput,
                isPersian = isPersian
            )
        }

        // Target External Coding Agent Selector
        item {
            VoidemPanel(
                modifier = Modifier.fillMaxWidth(),
                accentColor = VoidemSecondaryAccent
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isPersian) {
                            "۱. پرامپت را برای کدام هوش مصنوعی یا محیط کدنویسی می‌خواهید؟"
                        } else {
                            "1. Choose Target AI or Coding Agent:"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExternalAgentTarget.entries, key = { it.name }) { target ->
                            val selected = state.selectedTargetAgent == target
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectExternalAgentTarget(target)
                                },
                                label = {
                                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                        Text(
                                            text = target.displayName,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (isPro) {
                                            Text(
                                                text = target.formatHint,
                                                fontSize = 9.sp,
                                                fontFamily = MonoFontFamily,
                                                color = if (selected) VoidemPrimaryAccent else VoidemMutedText
                                            )
                                        }
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VoidemSecondaryAccent.copy(alpha = 0.25f),
                                    selectedLabelColor = VoidemPrimaryText
                                ),
                                modifier = Modifier.testTag("agent_target_${target.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isPersian) {
                            "۲. افزودن خودکار دانش و قوانین پروژه به پرامپت:"
                        } else {
                            "2. Include Project Memory & Rules:"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.memories, key = { it.id }) { mem ->
                            val isInjected = state.selectedContextMemoryIds.contains(mem.id)
                            FilterChip(
                                selected = isInjected,
                                onClick = { viewModel.toggleMemoryContextInjection(mem.id) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Memory,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (isInjected) VoidemNeonCyan else VoidemMutedText
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (isPro) "${mem.title} (${mem.tokenSize})" else mem.title,
                                        fontSize = 10.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VoidemNeonCyan.copy(alpha = 0.18f),
                                    selectedLabelColor = VoidemPrimaryText
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isPersian) "الگوهای آماده (با یک لمس جایگذاری کنید):" else "Quick Templates (1-Tap Fill):",
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickPromptTemplates, key = { it.first }) { (label, fullPrompt) ->
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { promptDirectiveInput = fullPrompt },
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemPrimaryAccent.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.4f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = VoidemPrimaryAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = promptDirectiveInput,
                        onValueChange = { promptDirectiveInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forge_directive_input"),
                        placeholder = {
                            Text(
                                text = if (isPersian) {
                                    "هدف مهندسی، ویژگی جدید یا معماری مورد نظر را بنویسید..."
                                } else {
                                    "Describe engineering objective, feature spec, or refactoring goal..."
                                },
                                fontSize = 12.sp,
                                color = VoidemMutedText
                            )
                        },
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.compileNewPromptArtifact(promptDirectiveInput)
                            promptDirectiveInput = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("compile_prompt_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Bolt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) {
                                "ساخت پرامپت مهندسی ساختاریافته"
                            } else {
                                "COMPILE STRUCTURED PROMPT"
                            },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.compileCouncilFindingsIntoForgePrompt()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("compile_from_council_button"),
                        border = BorderStroke(1.dp, VoidemSuccess),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = VoidemSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) {
                                "ساخت خودکار پرامپت از نتیجه شورای هوش مصنوعی"
                            } else {
                                "SYNTHESIZE PROMPT FROM AI COUNCIL VERDICT"
                            },
                            color = VoidemSuccess,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Active Compiled Prompt Artifact Display
        activePrompt?.let { artifact ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artifact.title,
                                    color = VoidemPrimaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${artifact.targetAgent.displayName} • ${artifact.versionTag} • ${artifact.timestamp}",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemSuccess.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, VoidemSuccess)
                            ) {
                                Text(
                                    text = if (isPro) {
                                        "QUALITY ${artifact.qualityScore}% • ~${artifact.estimatedTokens} TOK"
                                    } else {
                                        if (isPersian) "کیفیت ${artifact.qualityScore}٪" else "${artifact.qualityScore}% Quality"
                                    },
                                    color = VoidemSuccess,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VoidemSurfaceElevated)
                                .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = artifact.compiledContent,
                                color = VoidemNeonCyan,
                                fontSize = 11.sp,
                                fontFamily = MonoFontFamily,
                                lineHeight = 16.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(artifact.compiledContent))
                                    viewModel.notifyBanner(
                                        if (isPersian) "پرامپت کامپایل‌شده در کلیپ‌بورد کپی شد." else "Compiled prompt copied to clipboard."
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, VoidemPrimaryAccent)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = VoidemPrimaryAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "کپی پرامپت" else "Copy",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 11.sp
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.exportPromptToObsidianVault(artifact.id)
                                    viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT)
                                },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, VoidemWarning)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Code,
                                    contentDescription = null,
                                    tint = VoidemWarning,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "ذخیره در یادداشت‌ها" else "Save to Vault",
                                    color = VoidemWarning,
                                    fontSize = 11.sp
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    DevenPersistenceManager.shareTextArtifact(
                                        context = context,
                                        title = "DEVEN Prompt • ${artifact.title}",
                                        content = artifact.compiledContent
                                    )
                                },
                                border = BorderStroke(1.dp, VoidemSecondaryAccent)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = if (isPersian) "اشتراک‌گذاری پرامپت" else "Share Prompt",
                                    tint = VoidemSecondaryAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Progressive Disclosure: Prompt Revision Studio & Version History
        item {
            VoidemExpandableProSection(
                titleFa = "بازنگری نسخه‌ها و تاریخچه پرامپت‌ها (${state.compiledPrompts.size} نسخه)",
                titleEn = "Prompt Revision Studio & Version History (${state.compiledPrompts.size})",
                isPersian = isPersian,
                accentColor = VoidemSecondaryAccent,
                badgeText = "${state.promptRevisionHistory.size} REV"
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VoidemPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prompt_revision_studio_panel"),
                        accentColor = VoidemSecondaryAccent
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            var refinementNote by remember {
                                mutableStateOf("Enforce zero-trust MCP idempotency & 11-section spec")
                            }

                            OutlinedTextField(
                                value = refinementNote,
                                onValueChange = { refinementNote = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("prompt_refinement_focus_input"),
                                singleLine = true,
                                label = {
                                    Text(
                                        text = if (isPersian) "محور بهبود و بازنگری نسخه جدید پرامپت" else "Iterative Refinement Focus",
                                        fontSize = 10.sp
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Button(
                                onClick = { viewModel.refineActivePromptWithCouncilAndFacts(refinementNote) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("refine_active_prompt_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSecondaryAccent.copy(alpha = 0.24f),
                                    contentColor = VoidemPrimaryText
                                ),
                                border = BorderStroke(1.dp, VoidemSecondaryAccent),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) {
                                        "بازنگری پرامپت با سنتز شورا (+v0.1)"
                                    } else {
                                        "Refine Prompt with Council Synthesis (+v0.1)"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            state.promptRevisionHistory.take(4).forEach { rev ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(VoidemSurfaceElevated)
                                        .border(1.dp, VoidemBorderSubtle, RoundedCornerShape(8.dp))
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${rev.versionTag} • ${rev.targetAgent.displayName} • Q-Score ${rev.qualityScore}%",
                                            color = VoidemPrimaryText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily
                                        )
                                        Text(
                                            text = "${rev.refinementFocusNote} (${rev.timestamp})",
                                            color = VoidemSecondaryText,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { viewModel.restorePromptRevisionSnapshot(rev.id) },
                                        modifier = Modifier.testTag("restore_prompt_rev_${rev.id}"),
                                        border = BorderStroke(1.dp, VoidemPrimaryAccent),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = if (isPersian) "بازیابی نسخه" else "Restore",
                                            color = VoidemPrimaryAccent,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    state.compiledPrompts.forEach { item ->
                        val isCurrent = item.id == activePrompt?.id
                        VoidemPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectPromptArtifact(item.id) },
                            accentColor = if (isCurrent) VoidemPrimaryAccent else VoidemBorderSubtle
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${item.targetAgent.displayName} • ${item.versionTag}",
                                        color = VoidemSecondaryText,
                                        fontSize = 10.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Text(
                                    text = item.timestamp,
                                    color = VoidemPrimaryAccent,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }

        // Advanced Prompt Diagnostics, Benchmark, Diff, Sandbox, Refactor, Compression & Schema
        forgeAdvancedDiagnosticsItems(
            state = state,
            viewModel = viewModel,
            isPersian = isPersian
        )
    }
}
