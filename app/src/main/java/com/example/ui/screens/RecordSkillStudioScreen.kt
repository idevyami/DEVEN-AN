package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.AppScreen
import com.example.skills.RecordedSkill
import com.example.skills.SkillCategory
import com.example.skills.SkillStepActionType
import com.example.skills.VisionAnalysisUiState
import com.example.ui.components.DevenMinimalPillTabBar
import com.example.ui.components.MinimalPillTabItem
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemEmptyState
import com.example.ui.components.Wave15TextToSkillAiBuilderCard
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.viewmodel.MainViewModel

enum class RecordSkillStudioTab(
    val titleEn: String,
    val titleFa: String,
    val icon: ImageVector,
    val tagKey: String
) {
    STEP_BUILDER("Step Builder", "سازنده گام‌ها", Icons.Default.Build, "step_builder"),
    GEMINI_COMPILER("Gemini Compiler", "کامپایلر Gemini", Icons.Default.AutoAwesome, "gemini_compiler"),
    AUTO_CAPTURE("Auto-Capture", "ضبط خودکار", Icons.Default.Bolt, "auto_capture"),
    IMPORTER("Importer", "ایمپورت", Icons.Default.Download, "importer"),
    FLOW_AND_CHAINS("Flow & Chains", "گراف و زنجیره", Icons.Default.AccountTree, "flow_chains"),
    LIBRARY("Library", "کتابخانه", Icons.AutoMirrored.Filled.LibraryBooks, "library"),
    GALLERY_CLOUD("Templates & Cloud", "گالری و ابر", Icons.Default.CloudDownload, "gallery_cloud"),
    TRIGGERS("Triggers", "زمان‌بند", Icons.Default.Schedule, "triggers")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordSkillStudioScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recordedSkills by viewModel.recordedSkills.collectAsStateWithLifecycle()
    val isRecording by viewModel.isSkillRecordingActive.collectAsStateWithLifecycle()
    val draftSteps by viewModel.draftSkillSteps.collectAsStateWithLifecycle()
    val draftParams by viewModel.draftSkillParameters.collectAsStateWithLifecycle()
    val synthesisState by viewModel.skillSynthesisState.collectAsStateWithLifecycle()
    val latestRunReport by viewModel.latestSkillRunReport.collectAsStateWithLifecycle()
    val skillSchedules by viewModel.skillTriggerSchedules.collectAsStateWithLifecycle()
    val backgroundRunLogs by viewModel.skillBackgroundRunLogs.collectAsStateWithLifecycle()
    val skillChains by viewModel.skillChains.collectAsStateWithLifecycle()
    val latestChainReport by viewModel.latestChainRunReport.collectAsStateWithLifecycle()
    val liveChainNodeStatuses by viewModel.liveChainNodeStatuses.collectAsStateWithLifecycle()
    val liveSkillStepStatuses by viewModel.liveSkillStepStatuses.collectAsStateWithLifecycle()
    val visionState by viewModel.visionAnalysisState.collectAsStateWithLifecycle()
    val cloudSharedSkills by viewModel.cloudSharedSkills.collectAsStateWithLifecycle()
    val templatePresets by viewModel.templatePresets.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val textToSkillState by viewModel.textToSkillState.collectAsStateWithLifecycle()
    val isFa = state.isPersian
    val context = LocalContext.current

    var selectedTab by remember { mutableStateOf(RecordSkillStudioTab.STEP_BUILDER) }
    var preselectedScheduleSkillId by remember { mutableStateOf<String?>(null) }
    var skillPendingParams by remember { mutableStateOf<RecordedSkill?>(null) }
    var showRunTrace by remember(latestRunReport?.runId) { mutableStateOf(latestRunReport != null) }

    // Draft metadata shared between Step Builder & Library "Edit Steps"
    var draftTitle by remember { mutableStateOf("") }
    var draftDescription by remember { mutableStateOf("") }
    var draftVoiceTrigger by remember { mutableStateOf("") }
    var draftCategory by remember { mutableStateOf(SkillCategory.HYBRID_OMNI) }

    // Library filters
    var librarySearch by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf<SkillCategory?>(null) }

    val pulseAlpha by rememberInfiniteTransition(label = "rec_pulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "rec_alpha"
    )

    skillPendingParams?.let { targetSkill ->
        SkillParameterFillDialog(
            skill = targetSkill,
            isPersian = isFa,
            onDismiss = { skillPendingParams = null },
            onConfirmRun = { values, imageUri ->
                viewModel.executeRecordedSkill(targetSkill.id, values, context, imageUri)
                skillPendingParams = null
                showRunTrace = true
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidemBackground)
            .testTag("record_skill_studio_screen")
    ) {
        // 1. Clean Borderless iOS Studio Header (Single Focused Row)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFa) "استودیو مهارت‌ها" else "Skill Studio",
                    color = VoidemPrimaryText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isFa) {
                        "${recordedSkills.size} مهارت آماده • ساخت، ضبط و اجرای خودکار"
                    } else {
                        "${recordedSkills.size} skills ready • Build, record & automate"
                    },
                    color = VoidemSecondaryText,
                    fontSize = 12.sp,
                    fontFamily = AppFontFamily
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.pushWorkspaceToFirestoreCloud(context) }
                        .testTag("studio_sync_all_skills_cloud_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurface,
                    border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = if (isFa) "همگام‌سازی ابر" else "Cloud Sync",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Button(
                    onClick = { viewModel.toggleSkillRecordingMode() },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("studio_rec_toggle_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) VoidemDanger else VoidemDanger.copy(alpha = 0.14f),
                        contentColor = if (isRecording) Color.White else VoidemDanger
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FiberManualRecord,
                        contentDescription = if (isFa) "ضبط مهارت" else "Toggle Recording",
                        modifier = Modifier
                            .size(11.dp)
                            .alpha(if (isRecording) pulseAlpha else 1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRecording) {
                            if (isFa) "در حال ضبط" else "LIVE"
                        } else {
                            if (isFa) "ضبط" else "REC"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        // 2. Unified Minimalist Pill Tab Bar (Matching Floating Bottom Dock)
        val tabs = RecordSkillStudioTab.entries
        val pillTabs = remember(
            isFa,
            recordedSkills.size,
            skillChains.size,
            templatePresets.size,
            cloudSharedSkills.size,
            skillSchedules.size
        ) {
            tabs.map { tab ->
                val label = when (tab) {
                    RecordSkillStudioTab.LIBRARY -> "${if (isFa) tab.titleFa else tab.titleEn} (${recordedSkills.size})"
                    RecordSkillStudioTab.FLOW_AND_CHAINS -> "${if (isFa) tab.titleFa else tab.titleEn} (${skillChains.size})"
                    RecordSkillStudioTab.GALLERY_CLOUD -> "${if (isFa) tab.titleFa else tab.titleEn} (${templatePresets.size + cloudSharedSkills.size})"
                    RecordSkillStudioTab.TRIGGERS -> "${if (isFa) tab.titleFa else tab.titleEn} (${skillSchedules.size})"
                    else -> if (isFa) tab.titleFa else tab.titleEn
                }
                MinimalPillTabItem(
                    id = tab.tagKey,
                    label = label,
                    icon = tab.icon,
                    testTag = "skill_studio_tab_${tab.tagKey}"
                )
            }
        }
        DevenMinimalPillTabBar(
            tabs = pillTabs,
            selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
            isDarkTheme = state.isDarkTheme,
            onSelectIndex = { idx -> selectedTab = tabs[idx] },
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("record_skill_studio_tab_row")
        )

        // 3. Active Mode Content with smooth AnimatedContent transition
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "record_skill_studio_tab_content",
            modifier = Modifier.weight(1f)
        ) { activeTab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (visionState !is VisionAnalysisUiState.Idle) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = VoidemSurfaceElevated,
                            border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                VoidemBadge(text = "GEMINI 4 VISION", color = VoidemNeonCyan)
                                when (val v = visionState) {
                                    is VisionAnalysisUiState.Loading -> Text(v.label, color = VoidemNeonCyan, fontSize = 12.sp)
                                    is VisionAnalysisUiState.Success -> Text(v.resultText.take(280), color = VoidemPrimaryText, fontSize = 11.sp)
                                    is VisionAnalysisUiState.Error -> Text(v.message, color = VoidemDanger, fontSize = 11.sp)
                                    else -> Unit
                                }
                            }
                        }
                    }
                }

                val activeReport = latestRunReport
                if (showRunTrace && activeReport != null) {
                    item {
                        SkillExecutionTraceCard(
                            report = activeReport,
                            isPersian = isFa,
                            onDismiss = { showRunTrace = false },
                            onSaveTraceToObsidian = { title, body ->
                                viewModel.relayOutputToObsidianAndTask(title, body, "SKILL_RUN")
                            },
                            onPromoteTraceToTask = { taskTitle ->
                                viewModel.promoteGeminiTaskToActiveProject(taskTitle)
                            }
                        )
                    }
                }

                when (activeTab) {
                    RecordSkillStudioTab.STEP_BUILDER -> {
                        item {
                            StepBuilderModeSection(
                                isPersian = isFa,
                                draftSteps = draftSteps,
                                draftParams = draftParams,
                                draftTitle = draftTitle,
                                onDraftTitleChange = { draftTitle = it },
                                draftDescription = draftDescription,
                                onDraftDescriptionChange = { draftDescription = it },
                                draftVoiceTrigger = draftVoiceTrigger,
                                onDraftVoiceTriggerChange = { draftVoiceTrigger = it },
                                draftCategory = draftCategory,
                                onDraftCategoryChange = { draftCategory = it },
                                onAddStep = { type, fa, en, target, payload, approval ->
                                    viewModel.addDraftSkillStep(type, fa, en, target, payload, approval)
                                },
                                onMoveStep = { id, up -> viewModel.moveDraftSkillStep(id, up) },
                                onRemoveStep = { id -> viewModel.removeDraftSkillStep(id) },
                                onAddParam = { k, fa, en, def -> viewModel.addDraftSkillParameter(k, fa, en, def) },
                                onRemoveParam = { k -> viewModel.removeDraftSkillParameter(k) },
                                onSaveSkill = {
                                    viewModel.saveDraftRecordedSkill(
                                        titleFa = draftTitle,
                                        titleEn = draftTitle,
                                        descriptionFa = draftDescription,
                                        descriptionEn = draftDescription,
                                        category = draftCategory,
                                        voiceTriggerPhrase = draftVoiceTrigger
                                    )
                                    draftTitle = ""
                                    draftDescription = ""
                                    draftVoiceTrigger = ""
                                    selectedTab = RecordSkillStudioTab.LIBRARY
                                }
                            )
                        }
                    }

                    RecordSkillStudioTab.GEMINI_COMPILER -> {
                        item(key = "wave15_text_to_skill_builder") {
                            Wave15TextToSkillAiBuilderCard(
                                builderState = textToSkillState,
                                isPersian = isFa,
                                onPromptChange = { viewModel.updateTextToSkillPrompt(it) },
                                onGenerate = { viewModel.generateSkillFromNaturalLanguage() },
                                onSaveOnly = {
                                    if (viewModel.saveGeneratedAiSkillToLibrary(runImmediately = false, context = context)) {
                                        selectedTab = RecordSkillStudioTab.LIBRARY
                                    }
                                },
                                onSaveAndRun = {
                                    if (viewModel.saveGeneratedAiSkillToLibrary(runImmediately = true, context = context)) {
                                        showRunTrace = true
                                    }
                                },
                                onClearDraft = { viewModel.clearTextToSkillDraft() }
                            )
                        }
                        item {
                            GeminiCompilerModeSection(
                                isPersian = isFa,
                                synthesisState = synthesisState,
                                onSynthesizeSkill = { prompt -> viewModel.synthesizeSkillWithLiveGemini(prompt) },
                                onSynthesizeVisionSkill = { uri, hint ->
                                    viewModel.analyzeImageAndSynthesizeSkillWithGemini(context, uri, hint)
                                },
                                onOpenLibrary = { selectedTab = RecordSkillStudioTab.LIBRARY }
                            )
                        }
                    }

                    RecordSkillStudioTab.AUTO_CAPTURE -> {
                        item {
                            AutoCaptureModeSection(
                                state = state,
                                isRecordingActive = isRecording,
                                isPersian = isFa,
                                onToggleRecording = { viewModel.toggleSkillRecordingMode() },
                                onCaptureSteroidsAndCouncil = {
                                    viewModel.captureSkillFromSteroidsAndCouncil()
                                    selectedTab = RecordSkillStudioTab.LIBRARY
                                },
                                onStageMcpStepToBuilder = { toolName, targetPath ->
                                    viewModel.addDraftSkillStep(
                                        actionType = SkillStepActionType.MCP_TOOL_CALL,
                                        titleFa = "اجرای ابزار محلی $toolName",
                                        titleEn = "Run Local MCP $toolName",
                                        targetAppOrControl = toolName,
                                        payloadTemplate = targetPath
                                    )
                                    selectedTab = RecordSkillStudioTab.STEP_BUILDER
                                }
                            )
                        }
                    }

                    RecordSkillStudioTab.IMPORTER -> {
                        item {
                            ImporterModeSection(
                                state = state,
                                isPersian = isFa,
                                onImportRawSkillMarkdown = { raw ->
                                    if (viewModel.importSkillFromRawMarkdown(raw) != null) {
                                        selectedTab = RecordSkillStudioTab.LIBRARY
                                    }
                                },
                                onConvertObsidianNote = { noteId ->
                                    viewModel.convertObsidianNoteToSkill(noteId)
                                    selectedTab = RecordSkillStudioTab.LIBRARY
                                },
                                onConvertAppControlMacro = { macroId ->
                                    viewModel.convertAppControlMacroToSkill(macroId)
                                    selectedTab = RecordSkillStudioTab.LIBRARY
                                }
                            )
                        }
                    }

                    RecordSkillStudioTab.FLOW_AND_CHAINS -> {
                        item {
                            VisualFlowAndChainsTabSection(
                                isPersian = isFa,
                                recordedSkills = recordedSkills,
                                skillChains = skillChains,
                                liveChainNodeStatuses = liveChainNodeStatuses,
                                liveSkillStepStatuses = liveSkillStepStatuses,
                                latestChainReport = latestChainReport,
                                onCreateChain = { title, firstId, secondId, condition, keyword, thirdId ->
                                    viewModel.createSkillChain(
                                        titleFa = title,
                                        titleEn = title,
                                        firstSkillId = firstId,
                                        secondSkillId = secondId,
                                        branchCondition = condition,
                                        conditionKeyword = keyword,
                                        thirdSkillId = thirdId
                                    )
                                },
                                onRunChain = { chainId, initialInput ->
                                    viewModel.executeSkillChainWorkflow(chainId, initialInput, context)
                                },
                                onRunSingleSkill = { skillId ->
                                    viewModel.executeRecordedSkill(skillId, emptyMap(), context)
                                    showRunTrace = true
                                },
                                onReorderChainNodes = { chainId, fromIdx, toIdx ->
                                    viewModel.reorderSkillChainNodes(chainId, fromIdx, toIdx)
                                },
                                onCycleChainNodeCondition = { chainId, nodeId ->
                                    viewModel.cycleSkillChainNodeCondition(chainId, nodeId)
                                },
                                onReorderSkillSteps = { skillId, fromIdx, toIdx ->
                                    viewModel.reorderRecordedSkillSteps(skillId, fromIdx, toIdx)
                                }
                            )
                        }
                    }

                    RecordSkillStudioTab.LIBRARY -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = librarySearch,
                                    onValueChange = { librarySearch = it },
                                    label = {
                                        Text(
                                            text = if (isFa) "جستجو در مهارت‌ها و فرمان‌های صوتی..." else "Search skills & voice triggers...",
                                            fontSize = 12.sp
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("skill_library_search_input"),
                                    singleLine = true,
                                    colors = skillStudioFieldColors()
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { selectedCategoryFilter = null },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selectedCategoryFilter == null) VoidemPrimaryAccent else VoidemSurface,
                                        border = BorderStroke(1.dp, VoidemBorderSubtle)
                                    ) {
                                        Text(
                                            text = if (isFa) "همه" else "All",
                                            color = if (selectedCategoryFilter == null) Color.Black else VoidemPrimaryText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                    SkillCategory.entries.forEach { cat ->
                                        val active = selectedCategoryFilter == cat
                                        val color = categoryAccentColor(cat)
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { selectedCategoryFilter = if (active) null else cat },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (active) color else VoidemSurface,
                                            border = if (state.isDarkTheme && !active) null else BorderStroke(0.5.dp, color.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                text = if (isFa) cat.titleFa else cat.titleEn,
                                                color = if (active) Color.Black else color,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = AppFontFamily,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val filteredSkills = recordedSkills.filter { skill ->
                            val catMatch = selectedCategoryFilter == null || skill.category == selectedCategoryFilter
                            val q = librarySearch.trim().lowercase()
                            val queryMatch = q.isBlank() ||
                                skill.titleFa.lowercase().contains(q) ||
                                skill.titleEn.lowercase().contains(q) ||
                                skill.slug.lowercase().contains(q) ||
                                skill.voiceTriggerPhrase.lowercase().contains(q)
                            catMatch && queryMatch
                        }

                        if (filteredSkills.isEmpty()) {
                            item(key = "skills_library_empty_state") {
                                val hasFilter = librarySearch.isNotBlank() || selectedCategoryFilter != null
                                VoidemEmptyState(
                                    icon = Icons.AutoMirrored.Filled.LibraryBooks,
                                    title = if (hasFilter) {
                                        if (isFa) "مهارتی با این فیلتر پیدا نشد" else "No matching skills"
                                    } else {
                                        if (isFa) "هنوز مهارتی ثبت نشده است" else "No recorded skills yet"
                                    },
                                    subtitle = if (hasFilter) {
                                        if (isFa) "عبارت جستجو یا دسته‌بندی را تغییر دهید." else "Try clearing your search query or category filter."
                                    } else {
                                        if (isFa) "اولین مهارت خودکار خود را بسازید یا از گالری آماده نصب کنید." else "Create your first automated skill or install one from templates."
                                    },
                                    actionButtonText = if (hasFilter) {
                                        if (isFa) "پاک کردن فیلتر" else "Clear Filters"
                                    } else {
                                        if (isFa) "ساخت اولین مهارت" else "Create First Skill"
                                    },
                                    onActionClick = {
                                        if (hasFilter) {
                                            librarySearch = ""
                                            selectedCategoryFilter = null
                                        } else {
                                            selectedTab = RecordSkillStudioTab.STEP_BUILDER
                                        }
                                    }
                                )
                            }
                        }

                        items(filteredSkills, key = { it.id }) { skill ->
                            val hasVisionStep = skill.steps.any { it.actionType == SkillStepActionType.GEMINI_VISION_ANALYZE }
                            SkillLibraryCard(
                                skill = skill,
                                isPersian = isFa,
                                onRunClicked = {
                                    if (skill.parameters.isNotEmpty() || hasVisionStep) {
                                        skillPendingParams = skill
                                    } else {
                                        viewModel.executeRecordedSkill(skill.id, emptyMap(), context)
                                        showRunTrace = true
                                    }
                                },
                                onExportToObsidian = { viewModel.exportSkillToObsidianVault(skill.id) },
                                onSyncToCloud = { viewModel.pushSingleSkillToFirestore(context, skill.id) },
                                onTogglePinWidget = { viewModel.toggleSkillPinnedToWidget(skill.id, context) },
                                onToggleSchedule = {
                                    preselectedScheduleSkillId = skill.id
                                    selectedTab = RecordSkillStudioTab.TRIGGERS
                                },
                                onEditInDraft = {
                                    viewModel.loadSkillIntoDraftEditor(skill.id)
                                    draftTitle = if (isFa) skill.titleFa else skill.titleEn
                                    draftDescription = if (isFa) skill.descriptionFa else skill.descriptionEn
                                    draftVoiceTrigger = skill.voiceTriggerPhrase
                                    draftCategory = skill.category
                                    selectedTab = RecordSkillStudioTab.STEP_BUILDER
                                },
                                onDelete = { viewModel.deleteRecordedSkill(skill.id, context) }
                            )
                        }
                    }

                    RecordSkillStudioTab.GALLERY_CLOUD -> {
                        item {
                            TemplatesAndCloudGalleryTabSection(
                                isPersian = isFa,
                                isSignedIn = !cloudSyncState.signedInUid.isNullOrBlank(),
                                recordedSkills = recordedSkills,
                                templatePresets = templatePresets,
                                cloudSharedSkills = cloudSharedSkills,
                                onInstallTemplate = { presetId ->
                                    viewModel.installTemplatePreset(presetId)
                                },
                                onInstallCloudShared = { shared ->
                                    viewModel.installCloudSharedSkill(context, shared)
                                    selectedTab = RecordSkillStudioTab.LIBRARY
                                },
                                onPublishSkillToCloudGallery = { skillId ->
                                    viewModel.publishSkillToCloudGallery(context, skillId)
                                }
                            )
                        }
                    }

                    RecordSkillStudioTab.TRIGGERS -> {
                        item {
                            SkillSchedulerWorkManagerSection(
                                context = context,
                                isPersian = isFa,
                                recordedSkills = recordedSkills,
                                preselectedSkillId = preselectedScheduleSkillId,
                                schedules = skillSchedules,
                                runLogs = backgroundRunLogs,
                                onCreateSchedule = { skillId, mode, appEvt, hour, minute, intervalMins, delayMins, charging, wifi, batteryOk ->
                                    viewModel.createSkillBackgroundSchedule(
                                        context = context,
                                        skillId = skillId,
                                        triggerMode = mode,
                                        appEventType = appEvt,
                                        targetHour = hour,
                                        targetMinute = minute,
                                        intervalMinutes = intervalMins,
                                        oneTimeDelayMinutes = delayMins,
                                        requiresCharging = charging,
                                        requiresUnmeteredWifi = wifi,
                                        requiresBatteryNotLow = batteryOk
                                    )
                                },
                                onToggleSchedule = { scheduleId, enabled ->
                                    viewModel.toggleSkillScheduleEnabled(context, scheduleId, enabled)
                                },
                                onDeleteSchedule = { scheduleId ->
                                    viewModel.deleteSkillBackgroundSchedule(context, scheduleId)
                                },
                                onRunScheduleNow = { scheduleId ->
                                    viewModel.runSkillScheduleNowInBackground(context, scheduleId)
                                },
                                onSimulateAppEvent = { eventType ->
                                    viewModel.dispatchSkillAppEvent(context, eventType, "manual_studio_trigger")
                                },
                                onOpenObsidianDigest = {
                                    viewModel.syncDailyDigestIntoObsidianVault(context)
                                    viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT)
                                },
                                isDeveloperDiagnosticsEnabled = state.isDeveloperDiagnosticsEnabled
                            )
                        }
                    }
                }
            }
        }
    }
}
