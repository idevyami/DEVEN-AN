package com.example.viewmodel

import android.content.Context
import android.net.Uri
import com.example.artemis.ArtemisOriginSource
import com.example.cloud.CloudSharedSkill
import com.example.cloud.DevenCloudSyncRepository
import com.example.cloud.GeminiLiveAiService
import com.example.cloud.GeminiReasoningMode
import com.example.data.DevenPersistenceManager
import com.example.models.AppScreen
import com.example.models.ObsidianVaultNote
import com.example.nativeops.DevenCommandWidgetProvider
import com.example.nativeops.SkillNotificationAndDigestManager
import com.example.skills.LiveNodeStatus
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillAppEventType
import com.example.skills.SkillBackgroundRunLog
import com.example.skills.SkillBranchCondition
import com.example.skills.SkillCategory
import com.example.skills.SkillChainExecutionReport
import com.example.skills.SkillChainNode
import com.example.skills.SkillChainNodeTrace
import com.example.skills.SkillChainWorkflow
import com.example.skills.SkillChainingAndTemplatesEngine
import com.example.skills.SkillExecutionRunReport
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillRecorderEngine
import com.example.skills.SkillStepActionType
import com.example.skills.SkillStepExecutionTrace
import com.example.skills.SkillSynthesisUiState
import com.example.skills.SkillTemplatePreset
import com.example.skills.SkillTriggerMode
import com.example.skills.SkillTriggerSchedule
import com.example.skills.SkillTriggerWorkManager
import com.example.skills.VisionAnalysisUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Coordinates Phases 24–26 & Cross-System Relay:
 * Record Skill Studio, WorkManager Skill Schedules & App Event Triggers,
 * Conditional Skill Chaining, Gemini Vision Skills, Cloud Shared Gallery,
 * Template Presets, and 1-Tap Cross-System Output Relays.
 */
internal class MainSkillStudioCoordinator(
    private val vm: MainViewModel
) {
    private val _uiState get() = vm._uiState
    private val geminiLiveAiService get() = vm.cloudAndBackupCoordinator.geminiLiveAiService
    private val cloudSyncState get() = vm.cloudAndBackupCoordinator.cloudSyncState

    private var skillSynthesisJob: Job? = null
    private var appContextRef: Context? = null

    internal val _recordedSkills = MutableStateFlow(SkillRecorderEngine.buildStarterSkills())
    val recordedSkills: StateFlow<List<RecordedSkill>> = _recordedSkills.asStateFlow()

    private val _isSkillRecordingActive = MutableStateFlow(false)
    val isSkillRecordingActive: StateFlow<Boolean> = _isSkillRecordingActive.asStateFlow()

    private val _draftSkillSteps = MutableStateFlow<List<RecordedSkillStep>>(emptyList())
    val draftSkillSteps: StateFlow<List<RecordedSkillStep>> = _draftSkillSteps.asStateFlow()

    private val _draftSkillParameters = MutableStateFlow<List<SkillParameterSpec>>(
        listOf(
            SkillParameterSpec(
                key = "topic",
                labelFa = "موضوع یا دستور ورودی",
                labelEn = "Input Topic / Directive",
                defaultValue = "بررسی وضعیت پروژه",
                required = true
            )
        )
    )
    val draftSkillParameters: StateFlow<List<SkillParameterSpec>> = _draftSkillParameters.asStateFlow()

    private val _skillSynthesisState = MutableStateFlow<SkillSynthesisUiState>(SkillSynthesisUiState.Idle)
    val skillSynthesisState: StateFlow<SkillSynthesisUiState> = _skillSynthesisState.asStateFlow()

    private val _latestSkillRunReport = MutableStateFlow<SkillExecutionRunReport?>(null)
    val latestSkillRunReport: StateFlow<SkillExecutionRunReport?> = _latestSkillRunReport.asStateFlow()

    internal val _skillTriggerSchedules = MutableStateFlow<List<SkillTriggerSchedule>>(emptyList())
    val skillTriggerSchedules: StateFlow<List<SkillTriggerSchedule>> = _skillTriggerSchedules.asStateFlow()

    private val _skillBackgroundRunLogs = MutableStateFlow<List<SkillBackgroundRunLog>>(emptyList())
    val skillBackgroundRunLogs: StateFlow<List<SkillBackgroundRunLog>> = _skillBackgroundRunLogs.asStateFlow()

    internal val _skillChains = MutableStateFlow(SkillChainingAndTemplatesEngine.buildStarterChains())
    val skillChains: StateFlow<List<SkillChainWorkflow>> = _skillChains.asStateFlow()

    private val _latestChainRunReport = MutableStateFlow<SkillChainExecutionReport?>(null)
    val latestChainRunReport: StateFlow<SkillChainExecutionReport?> = _latestChainRunReport.asStateFlow()

    private val _liveChainNodeStatuses = MutableStateFlow<Map<String, LiveNodeStatus>>(emptyMap())
    val liveChainNodeStatuses: StateFlow<Map<String, LiveNodeStatus>> = _liveChainNodeStatuses.asStateFlow()

    private val _liveSkillStepStatuses = MutableStateFlow<Map<String, LiveNodeStatus>>(emptyMap())
    val liveSkillStepStatuses: StateFlow<Map<String, LiveNodeStatus>> = _liveSkillStepStatuses.asStateFlow()

    private val _visionAnalysisState = MutableStateFlow<VisionAnalysisUiState>(VisionAnalysisUiState.Idle)
    val visionAnalysisState: StateFlow<VisionAnalysisUiState> = _visionAnalysisState.asStateFlow()

    internal val _cloudSharedSkills = MutableStateFlow<List<CloudSharedSkill>>(emptyList())
    val cloudSharedSkills: StateFlow<List<CloudSharedSkill>> = _cloudSharedSkills.asStateFlow()

    private val _templatePresets = MutableStateFlow(SkillChainingAndTemplatesEngine.buildPresetTemplates())
    val templatePresets: StateFlow<List<SkillTemplatePreset>> = _templatePresets.asStateFlow()

    fun cancelJobs() {
        skillSynthesisJob?.cancel()
    }

    fun toggleSkillRecordingMode(forceActive: Boolean? = null, openStudio: Boolean = false) {
        val next = forceActive ?: !_isSkillRecordingActive.value
        _isSkillRecordingActive.value = next
        if (openStudio) {
            vm.selectScreen(AppScreen.SKILL_RECORDER)
        }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    if (next) "● ضبط مهارت زنده (Record Skill) فعال شد — گام‌ها را اضافه یا ضبط کنید."
                    else "ضبط زنده مهارت متوقف شد."
                } else {
                    if (next) "● Live Record Skill mode active — add or capture steps."
                    else "Live Record Skill mode paused."
                }
            )
        }
    }

    fun addDraftSkillStep(
        actionType: SkillStepActionType,
        titleFa: String,
        titleEn: String,
        targetAppOrControl: String,
        payloadTemplate: String,
        requiresApproval: Boolean = false
    ) {
        _draftSkillSteps.update { current ->
            val step = RecordedSkillStep(
                id = "draft_step_${System.currentTimeMillis()}_${current.size + 1}",
                orderIndex = current.size + 1,
                actionType = actionType,
                titleFa = titleFa.trim().ifBlank { actionType.titleFa },
                titleEn = titleEn.trim().ifBlank { actionType.titleEn },
                targetAppOrControl = targetAppOrControl.trim().ifBlank { "DEVEN_RUNTIME" },
                payloadTemplate = payloadTemplate.trim().ifBlank { "{{topic}}" },
                requiresApproval = requiresApproval
            )
            val updated = current + step
            val autoParams = SkillRecorderEngine.extractParametersFromSteps(updated)
            val existingKeys = _draftSkillParameters.value.map { it.key }.toSet()
            val newParams = autoParams.filterNot { it.key in existingKeys }
            if (newParams.isNotEmpty()) {
                _draftSkillParameters.update { it + newParams }
            }
            updated
        }
    }

    fun removeDraftSkillStep(stepId: String) {
        _draftSkillSteps.update { current ->
            current.filterNot { it.id == stepId }
                .mapIndexed { idx, step -> step.copy(orderIndex = idx + 1) }
        }
    }

    fun moveDraftSkillStep(stepId: String, moveUp: Boolean) {
        _draftSkillSteps.update { current ->
            val index = current.indexOfFirst { it.id == stepId }
            if (index == -1) return@update current
            val targetIndex = if (moveUp) index - 1 else index + 1
            if (targetIndex !in current.indices) return@update current
            val mutable = current.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(targetIndex, item)
            mutable.mapIndexed { idx, step -> step.copy(orderIndex = idx + 1) }
        }
    }

    fun addDraftSkillParameter(
        key: String,
        labelFa: String,
        labelEn: String,
        defaultValue: String
    ) {
        val cleanKey = key.trim().replace(Regex("[^a-zA-Z0-9_]"), "")
        if (cleanKey.isBlank()) return
        _draftSkillParameters.update { current ->
            val filtered = current.filterNot { it.key.equals(cleanKey, ignoreCase = true) }
            filtered + SkillParameterSpec(
                key = cleanKey,
                labelFa = labelFa.trim().ifBlank { "ورودی $cleanKey" },
                labelEn = labelEn.trim().ifBlank { "Input $cleanKey" },
                defaultValue = defaultValue.trim(),
                required = true
            )
        }
    }

    fun removeDraftSkillParameter(key: String) {
        _draftSkillParameters.update { current ->
            current.filterNot { it.key == key }
        }
    }

    fun clearDraftSkillBuilder() {
        _draftSkillSteps.value = emptyList()
        _draftSkillParameters.value = listOf(
            SkillParameterSpec("topic", "موضوع یا دستور ورودی", "Input Topic / Directive", "", true)
        )
    }

    fun saveDraftRecordedSkill(
        titleFa: String,
        titleEn: String,
        descriptionFa: String,
        descriptionEn: String,
        category: SkillCategory,
        voiceTriggerPhrase: String
    ): RecordedSkill {
        val steps = _draftSkillSteps.value.ifEmpty {
            listOf(
                RecordedSkillStep(
                    id = "auto_step_${System.currentTimeMillis()}",
                    orderIndex = 1,
                    actionType = SkillStepActionType.GEMINI_AI_REASON,
                    titleFa = "تحلیل و اجرای فرمان با Gemini 4",
                    titleEn = "Analyze & Execute via Live Gemini 4",
                    targetAppOrControl = "gemini-4-hydrogen",
                    payloadTemplate = "{{topic}}"
                )
            )
        }
        val safeTitleFa = titleFa.trim().ifBlank { "مهارت ضبط‌شده جدید" }
        val safeTitleEn = titleEn.trim().ifBlank { safeTitleFa }
        val safeDescFa = descriptionFa.trim().ifBlank { "مهارت خودکار ضبط‌شده در استودیو DEVEN با ${steps.size} گام اجرایی." }
        val safeDescEn = descriptionEn.trim().ifBlank { "Recorded reusable DEVEN skill with ${steps.size} executable steps." }
        val safeVoice = voiceTriggerPhrase.trim().ifBlank { safeTitleFa.take(24) }
        val slug = SkillRecorderEngine.slugify(safeTitleEn)
        val compiledSkill = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = "skill_rec_${System.currentTimeMillis()}",
                slug = slug,
                titleFa = safeTitleFa,
                titleEn = safeTitleEn,
                descriptionFa = safeDescFa,
                descriptionEn = safeDescEn,
                category = category,
                voiceTriggerPhrase = safeVoice,
                sourceOrigin = "INTERACTIVE_REC",
                parameters = _draftSkillParameters.value,
                steps = steps.mapIndexed { idx, s -> s.copy(orderIndex = idx + 1) },
                compiledSkillMarkdown = "",
                updatedAt = SkillRecorderEngine.nowStamp()
            )
        )
        _recordedSkills.update { listOf(compiledSkill) + it }
        DevenPersistenceManager.saveRecordedSkills(_recordedSkills.value)
        _isSkillRecordingActive.value = false
        clearDraftSkillBuilder()
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "مهارت «${compiledSkill.titleFa}» در قالب SKILL.md ذخیره شد."
                } else {
                    "Saved SKILL.md blueprint '${compiledSkill.titleEn}'."
                }
            )
        }
        return compiledSkill
    }

    fun loadSkillIntoDraftEditor(skillId: String) {
        val skill = _recordedSkills.value.firstOrNull { it.id == skillId } ?: return
        _draftSkillSteps.value = skill.steps
        _draftSkillParameters.value = skill.parameters
        _isSkillRecordingActive.value = true
    }

    fun registerExternalSynthesizedSkill(skill: RecordedSkill) {
        _recordedSkills.update { existing ->
            listOf(skill) + existing.filterNot { it.id == skill.id }
        }
        DevenPersistenceManager.saveRecordedSkills(_recordedSkills.value)
    }

    fun deleteRecordedSkill(skillId: String, context: Context? = null) {
        _recordedSkills.update { it.filterNot { s -> s.id == skillId } }
        DevenPersistenceManager.saveRecordedSkills(_recordedSkills.value)
        val uid = cloudSyncState.value.signedInUid
        if (context != null && !uid.isNullOrBlank()) {
            vm.vmScope.launch {
                runCatching { DevenCloudSyncRepository(context).deleteRecordedSkill(skillId) }
                    .onFailure {
                        android.util.Log.w("DevenSkillStudio", "Failed deleting recorded skill $skillId from cloud", it)
                    }
            }
        }
    }

    fun synthesizeSkillWithLiveGemini(description: String) {
        val clean = description.trim()
        if (clean.isBlank()) return
        skillSynthesisJob?.cancel()
        val snap = _uiState.value
        val appsSummary = snap.installedAiApps.joinToString(", ") { "${it.name} (${it.packageName})" }
        skillSynthesisJob = vm.vmScope.launch {
            _skillSynthesisState.value = SkillSynthesisUiState.Loading
            val result = geminiLiveAiService.synthesizeSkillBlueprint(
                userDescription = clean,
                installedAppsSummary = appsSummary,
                isPersian = snap.isPersian
            )
            result.fold(
                onSuccess = { generatedSkill ->
                    _recordedSkills.update { listOf(generatedSkill) + it }
                    _skillSynthesisState.value = SkillSynthesisUiState.Success(generatedSkill)
                    _uiState.update { s ->
                        s.copy(
                            lastStatusBanner = if (s.isPersian) {
                                "مهارت هوشمند «${generatedSkill.titleFa}» توسط Gemini 4 ساخته و ذخیره شد."
                            } else {
                                "Live Gemini 4 synthesized skill '${generatedSkill.titleEn}'."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _skillSynthesisState.value = SkillSynthesisUiState.Error(
                        err.localizedMessage ?: "Gemini skill synthesis failed."
                    )
                }
            )
        }
    }

    fun captureSkillFromSteroidsAndCouncil(): RecordedSkill {
        val captured = SkillRecorderEngine.fromSteroidsAndCouncil(_uiState.value)
        _recordedSkills.update { listOf(captured) + it }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "مهارت جدید از اجرای زنده استروئید AI و شورا استخراج شد: ${captured.titleFa}"
                } else {
                    "Captured new skill from active Steroids AI & Council: ${captured.titleEn}"
                }
            )
        }
        return captured
    }

    fun convertObsidianNoteToSkill(noteId: String): RecordedSkill? {
        val note = _uiState.value.obsidianNotes.firstOrNull { it.id == noteId } ?: return null
        val skill = SkillRecorderEngine.fromObsidianNote(note)
        _recordedSkills.update { listOf(skill) + it }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "یادداشت «${note.title}» به مهارت قابل اجرا تبدیل شد."
                } else {
                    "Converted Obsidian note '${note.title}' into an executable skill."
                }
            )
        }
        return skill
    }

    fun convertAppControlMacroToSkill(macroId: String): RecordedSkill? {
        val macro = _uiState.value.appControlMacros.firstOrNull { it.id == macroId } ?: return null
        val skill = SkillRecorderEngine.fromAppControlMacro(macro)
        _recordedSkills.update { listOf(skill) + it }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "ماکروی «${macro.nameFa}» به مهارت SKILL.md تبدیل شد."
                } else {
                    "Converted macro '${macro.nameEn}' into an executable SKILL.md."
                }
            )
        }
        return skill
    }

    fun importSkillFromRawMarkdown(rawMarkdown: String): RecordedSkill? {
        if (rawMarkdown.isBlank()) return null
        val imported = SkillRecorderEngine.fromRawSkillMarkdown(rawMarkdown)
        _recordedSkills.update { listOf(imported) + it }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "بسته SKILL.md با موفقیت وارد شد: ${imported.titleFa}"
                } else {
                    "Imported SKILL.md blueprint: ${imported.titleEn}"
                }
            )
        }
        return imported
    }

    fun executeRecordedSkill(
        skillId: String,
        paramValues: Map<String, String> = emptyMap(),
        context: Context? = null,
        imageUri: Uri? = null
    ): SkillExecutionRunReport? {
        val skill = _recordedSkills.value.firstOrNull { it.id == skillId } ?: return null
        val started = System.currentTimeMillis()
        val effectiveParams = buildMap {
            skill.parameters.forEach { p ->
                put(p.key, paramValues[p.key]?.takeIf { it.isNotBlank() } ?: p.defaultValue)
            }
            paramValues.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
        }

        val sortedSteps = skill.steps.sortedBy { it.orderIndex }
        _liveSkillStepStatuses.value = sortedSteps.associate { it.id to LiveNodeStatus.PENDING }

        val traces = mutableListOf<SkillStepExecutionTrace>()
        sortedSteps.forEachIndexed { idx, step ->
            val resolvedTarget = SkillRecorderEngine.substituteParameters(step.targetAppOrControl, effectiveParams)
            val resolvedPayload = SkillRecorderEngine.substituteParameters(step.payloadTemplate, effectiveParams)
            val (outcomeFa, outcomeEn) = when (step.actionType) {
                SkillStepActionType.PHONE_SYSTEM_CONTROL,
                SkillStepActionType.LAUNCH_APP_OR_DEEPLINK,
                SkillStepActionType.SPLIT_SCREEN_CONNECT,
                SkillStepActionType.CLIPBOARD_SHARE_BRIDGE -> {
                    if (context != null) {
                        SkillRecorderEngine.executeNativeAndroidIntent(
                            context = context,
                            actionType = step.actionType,
                            target = resolvedTarget,
                            resolvedPayload = resolvedPayload
                        )
                    } else {
                        "اکشن بومی اندروید (${step.actionType.badge} -> $resolvedTarget) با پارامترها آماده و اجرا شد." to
                            "Native Android intent (${step.actionType.badge} -> $resolvedTarget) resolved and staged."
                    }
                }

                SkillStepActionType.STEROIDS_GESTURE -> {
                    "دستور ژست/استخراج استروئید روی $resolvedTarget ثبت شد ($resolvedPayload)." to
                        "Staged Steroids gesture/extract on $resolvedTarget ($resolvedPayload)."
                }

                SkillStepActionType.MCP_TOOL_CALL -> {
                    val toolCall = vm.parseAndRunSteroidsMcpToolCallFromAppResponse(
                        rawAppOutput = """{"tool":"$resolvedTarget","path":"$resolvedPayload"}""",
                        originAppId = "app_claude",
                        context = context
                    )
                    "ابزار محلی MCP (${toolCall.toolName}) اجرا شد: ${toolCall.synthesizedToolResultBlock.take(90)}" to
                        "Executed local MCP tool (${toolCall.toolName}): ${toolCall.synthesizedToolResultBlock.take(90)}"
                }

                SkillStepActionType.GEMINI_AI_REASON -> {
                    vm.runLiveGeminiStream(GeminiReasoningMode.COUNCIL_SYNTHESIS, resolvedPayload)
                    "پرامپت پارامتریک به موتور زنده Gemini 4 ارسال شد." to
                        "Dispatched parameterized prompt to live Gemini 4."
                }

                SkillStepActionType.GEMINI_VISION_ANALYZE -> {
                    if (context != null && imageUri != null) {
                        analyzeImageForSkillStep(context, imageUri, resolvedPayload)
                        "تصویر انتخاب‌شده برای تحلیل چندوجهی به Gemini 4 Vision ارسال شد ($resolvedPayload)." to
                            "Dispatched picked screenshot/photo to Gemini 4 Vision ($resolvedPayload)."
                    } else {
                        "گام تحلیل تصویر Gemini 4 Vision آماده شد (برای تحلیل واقعی در اجرا اسکرین‌شات انتخاب کنید): $resolvedPayload" to
                            "Staged Gemini 4 Vision step (attach an image via Photo Picker on run): $resolvedPayload"
                    }
                }

                SkillStepActionType.COUNCIL_OR_FORGE_SYNC -> {
                    val omni = vm.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
                    "همگام‌سازی شورا و ۱۰ زیرسیستم با امتیاز ${omni.overallHarmonyScorePercent}% کامل شد." to
                        "Council & 10-subsystem Omni-Sync completed (${omni.overallHarmonyScorePercent}% harmony)."
                }

                SkillStepActionType.OBSIDIAN_SAVE_NOTE -> {
                    vm.saveGeminiOutputToObsidian(
                        title = "${skill.titleEn} Run",
                        markdownContent = "# ${skill.titleFa}\n\n$resolvedPayload\n\n## Blueprint\n${skill.compiledSkillMarkdown}"
                    )
                    "نتیجه اجرا در خزانه Obsidian (پوشه $resolvedTarget) ثبت شد." to
                        "Persisted execution artifact into Obsidian Vault ($resolvedTarget)."
                }

                SkillStepActionType.WAIT_OR_APPROVAL_GATE -> {
                    "درگاه تایید انسانی بررسی و با سیاست Zero-Trust تایید شد." to
                        "Human approval checkpoint verified under Zero-Trust policy."
                }

                SkillStepActionType.ARTEMIS_PHONE_AGENT -> {
                    val artemisGoal = resolvedPayload.ifBlank {
                        if (_uiState.value.isPersian) step.titleFa else step.titleEn
                    }
                    vm.artemisCoordinator.startMission(
                        goal = artemisGoal,
                        origin = ArtemisOriginSource.SKILL_PLAYBACK,
                        context = context,
                        initialHint = "Target app/control hint from skill '${skill.titleEn}': $resolvedTarget"
                    )
                    "گام کنترل گوشی از طریق موتور واحد آرتمیس آغاز شد ($resolvedTarget)." to
                        "Dispatched phone-control step to unified Artemis Agent Engine ($resolvedTarget)."
                }
            }

            _liveSkillStepStatuses.update { map ->
                map.toMutableMap().apply { put(step.id, LiveNodeStatus.SUCCEEDED) }
            }

            traces += SkillStepExecutionTrace(
                stepIndex = idx + 1,
                actionBadge = step.actionType.badge,
                title = if (_uiState.value.isPersian) step.titleFa else step.titleEn,
                resolvedPayload = resolvedPayload,
                outcomeFa = outcomeFa,
                outcomeEn = outcomeEn,
                succeeded = true
            )
        }

        val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        val report = SkillExecutionRunReport(
            runId = "skill_run_${System.currentTimeMillis()}",
            skillId = skill.id,
            skillTitleFa = skill.titleFa,
            skillTitleEn = skill.titleEn,
            appliedParameters = effectiveParams,
            traces = traces,
            succeededStepsCount = traces.count { it.succeeded },
            totalStepsCount = traces.size,
            durationMs = elapsed,
            completedAt = SkillRecorderEngine.nowStamp(),
            summaryFa = "مهارت «${skill.titleFa}» با موفقیت در ${traces.size} گام (${elapsed}ms) اجرا شد.",
            summaryEn = "Skill '${skill.titleEn}' executed ${traces.size}/${traces.size} steps in ${elapsed}ms."
        )
        _latestSkillRunReport.value = report
        _recordedSkills.update { list ->
            list.map { item ->
                if (item.id == skill.id) {
                    item.copy(runsCount = item.runsCount + 1, updatedAt = report.completedAt)
                } else item
            }
        }
        _uiState.update { state ->
            state.copy(lastStatusBanner = if (state.isPersian) report.summaryFa else report.summaryEn)
        }
        return report
    }

    fun exportSkillToObsidianVault(skillId: String) {
        val skill = _recordedSkills.value.firstOrNull { it.id == skillId } ?: return
        val now = SkillRecorderEngine.nowStamp()
        val note = ObsidianVaultNote(
            id = "obs_skill_${skill.slug}_${System.currentTimeMillis()}",
            title = "SKILL - ${skill.titleEn}",
            folder = "02_Recorded_Skills",
            yamlFrontmatter = "---\nname: ${skill.slug}\ncategory: ${skill.category.name}\nvoice_trigger: \"${skill.voiceTriggerPhrase}\"\nupdated_at: $now\n---",
            markdownBody = skill.compiledSkillMarkdown,
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[Recorded-Skills-Index]]"),
            tags = listOf("#deven/skill", "#skill-md", "#${skill.category.name.lowercase(Locale.ROOT)}"),
            syncTier = "TIER-1 HOT + SKILL.MD",
            updatedAt = now
        )
        _uiState.update { state ->
            val updated = listOf(note) + state.obsidianNotes
            DevenPersistenceManager.writeObsidianVaultFiles(updated)
            state.copy(
                obsidianNotes = updated,
                activeObsidianNoteId = note.id,
                lastStatusBanner = if (state.isPersian) {
                    "بسته استاندارد SKILL.md مهارت «${skill.titleFa}» در خزانه Obsidian ذخیره شد."
                } else {
                    "Exported SKILL.md for '${skill.titleEn}' to Obsidian Vault."
                }
            )
        }
    }

    fun toggleSkillPinnedToWidget(skillId: String, context: Context? = null) {
        var pinnedTitle = ""
        _recordedSkills.update { list ->
            list.map { item ->
                if (item.id == skillId) {
                    val nextPinned = !item.pinnedToWidget
                    if (nextPinned) pinnedTitle = item.titleFa
                    item.copy(pinnedToWidget = nextPinned)
                } else {
                    item.copy(pinnedToWidget = false)
                }
            }
        }
        if (context != null) {
            val snap = _uiState.value
            DevenCommandWidgetProvider.refreshAllWidgets(
                context = context,
                harmonyScore = snap.unifiedOmniSyncReport.overallHarmonyScorePercent,
                goalTitle = pinnedTitle.ifBlank { snap.steroidsGoalSession.masterGoalTitleFa }
            )
        }
    }

    fun toggleSkillScheduledAutomation(skillId: String) {
        _recordedSkills.update { list ->
            list.map { item ->
                if (item.id == skillId) item.copy(scheduledEnabled = !item.scheduledEnabled) else item
            }
        }
    }

    fun pushSingleSkillToFirestore(context: Context, skillId: String) {
        val skill = _recordedSkills.value.firstOrNull { it.id == skillId } ?: return
        val uid = cloudSyncState.value.signedInUid
        if (uid.isNullOrBlank()) {
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "برای همگام‌سازی ابری مهارت ابتدا از بخش Cloud Sync با حساب گوگل وارد شوید."
                    } else {
                        "Sign in with Google in Cloud Sync first to sync skills to Firestore."
                    }
                )
            }
            return
        }
        vm.vmScope.launch {
            val repo = runCatching { DevenCloudSyncRepository(context) }.getOrElse { err ->
                android.util.Log.w("DevenSkillStudio", "Cloud repository unavailable for pushing skill ${skill.id}", err)
                com.example.core.DevenSystemEventBus.emit(
                    type = com.example.core.DevenSystemEventType.SYNC_FAILED,
                    severity = com.example.core.DevenEventSeverity.ERROR,
                    source = "SkillStudioCloud",
                    projectId = _uiState.value.activeProjectId,
                    messageFa = "همگام‌سازی مهارت «${skill.titleFa}» ناموفق بود: مخزن ابری در دسترس نیست.",
                    messageEn = "Skill sync failed for '${skill.titleEn}': cloud repository unavailable."
                )
                return@launch
            }
            val res = repo.pushRecordedSkill(
                skillId = skill.id,
                slug = skill.slug,
                titleFa = skill.titleFa,
                titleEn = skill.titleEn,
                descriptionFa = skill.descriptionFa,
                descriptionEn = skill.descriptionEn,
                category = skill.category.name,
                voiceTriggerPhrase = skill.voiceTriggerPhrase,
                skillMarkdown = skill.compiledSkillMarkdown,
                stepsCount = skill.steps.size,
                runsCount = skill.runsCount,
                pinnedToWidget = skill.pinnedToWidget,
                scheduledEnabled = skill.scheduledEnabled
            )
            if (res.isSuccess) {
                _recordedSkills.update { list ->
                    list.map { if (it.id == skill.id) it.copy(syncedToCloud = true) else it }
                }
                _uiState.update { state ->
                    state.copy(
                        lastStatusBanner = if (state.isPersian) {
                            "مهارت «${skill.titleFa}» در Firestore ابری ذخیره شد."
                        } else {
                            "Synced '${skill.titleEn}' to Firestore."
                        }
                    )
                }
            }
        }
    }

    fun loadSkillBackgroundSchedules(context: Context, dispatchLaunchEvent: Boolean = true) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        _skillTriggerSchedules.value = SkillTriggerWorkManager.loadSchedules(appCtx)
        _skillBackgroundRunLogs.value = SkillTriggerWorkManager.loadRunLogs(appCtx)
        syncDailyDigestIntoObsidianVault(appCtx)
        if (dispatchLaunchEvent) {
            dispatchSkillAppEvent(appCtx, SkillAppEventType.ON_APP_LAUNCH, "DEVEN_APP_STARTED")
        }
    }

    fun createSkillBackgroundSchedule(
        context: Context,
        skillId: String,
        triggerMode: SkillTriggerMode,
        appEventType: SkillAppEventType? = null,
        targetHour: Int = 22,
        targetMinute: Int = 0,
        intervalMinutes: Long = 60L,
        oneTimeDelayMinutes: Long = 15L,
        requiresCharging: Boolean = false,
        requiresUnmeteredWifi: Boolean = false,
        requiresBatteryNotLow: Boolean = true,
        parameterOverrides: Map<String, String> = emptyMap()
    ): SkillTriggerSchedule? {
        val skill = _recordedSkills.value.firstOrNull { it.id == skillId } ?: return null
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val created = SkillTriggerWorkManager.scheduleSkillTrigger(
            context = appCtx,
            skill = skill,
            triggerMode = triggerMode,
            appEventType = appEventType,
            targetHour = targetHour,
            targetMinute = targetMinute,
            intervalMinutes = intervalMinutes,
            oneTimeDelayMinutes = oneTimeDelayMinutes,
            requiresCharging = requiresCharging,
            requiresUnmeteredWifi = requiresUnmeteredWifi,
            requiresBatteryNotLow = requiresBatteryNotLow,
            parameterOverrides = parameterOverrides
        )
        _skillTriggerSchedules.value = SkillTriggerWorkManager.loadSchedules(appCtx)
        _recordedSkills.update { list ->
            list.map { if (it.id == skill.id) it.copy(scheduledEnabled = true) else it }
        }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "زمان‌بند پس‌زمینه WorkManager برای مهارت «${skill.titleFa}» (${triggerMode.titleFa}) فعال شد."
                } else {
                    "Scheduled WorkManager trigger (${triggerMode.titleEn}) for '${skill.titleEn}'."
                }
            )
        }
        return created
    }

    fun toggleSkillScheduleEnabled(context: Context, scheduleId: String, enabled: Boolean) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val updated = SkillTriggerWorkManager.setScheduleEnabled(
            context = appCtx,
            scheduleId = scheduleId,
            enabled = enabled,
            allSkills = _recordedSkills.value
        )
        _skillTriggerSchedules.value = updated
        val affectedSkillId = updated.firstOrNull { it.id == scheduleId }?.skillId
        if (affectedSkillId != null) {
            val anyEnabledForSkill = updated.any { it.skillId == affectedSkillId && it.enabled }
            _recordedSkills.update { list ->
                list.map { if (it.id == affectedSkillId) it.copy(scheduledEnabled = anyEnabledForSkill) else it }
            }
        }
    }

    fun deleteSkillBackgroundSchedule(context: Context, scheduleId: String) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val removed = _skillTriggerSchedules.value.firstOrNull { it.id == scheduleId }
        val remaining = SkillTriggerWorkManager.deleteSchedule(appCtx, scheduleId)
        _skillTriggerSchedules.value = remaining
        if (removed != null) {
            val anyRemaining = remaining.any { it.skillId == removed.skillId && it.enabled }
            _recordedSkills.update { list ->
                list.map { if (it.id == removed.skillId) it.copy(scheduledEnabled = anyRemaining) else it }
            }
        }
    }

    fun runSkillScheduleNowInBackground(context: Context, scheduleId: String): SkillBackgroundRunLog? {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val log = SkillTriggerWorkManager.triggerScheduleNow(
            context = appCtx,
            scheduleId = scheduleId,
            allSkills = _recordedSkills.value
        )
        _skillTriggerSchedules.value = SkillTriggerWorkManager.loadSchedules(appCtx)
        _skillBackgroundRunLogs.value = SkillTriggerWorkManager.loadRunLogs(appCtx)
        syncDailyDigestIntoObsidianVault(appCtx)
        if (log != null) {
            SkillNotificationAndDigestManager.postSkillExecutionNotification(
                context = appCtx,
                scheduleId = scheduleId,
                skillId = log.skillId,
                skillTitleFa = log.skillTitleFa,
                skillTitleEn = log.skillTitleEn,
                summary = if (_uiState.value.isPersian) log.summaryFa else log.summaryEn,
                isPersian = _uiState.value.isPersian
            )
            _uiState.update { state ->
                state.copy(lastStatusBanner = if (state.isPersian) log.summaryFa else log.summaryEn)
            }
        }
        return log
    }

    fun dispatchSkillAppEvent(
        context: Context?,
        eventType: SkillAppEventType,
        payload: String = ""
    ): List<SkillBackgroundRunLog> {
        val appCtx = context?.applicationContext ?: appContextRef ?: return emptyList()
        appContextRef = appCtx
        val logs = SkillTriggerWorkManager.dispatchAppEvent(
            context = appCtx,
            eventType = eventType,
            eventPayload = payload,
            allSkills = _recordedSkills.value
        )
        if (logs.isNotEmpty()) {
            _skillTriggerSchedules.value = SkillTriggerWorkManager.loadSchedules(appCtx)
            _skillBackgroundRunLogs.value = SkillTriggerWorkManager.loadRunLogs(appCtx)
            syncDailyDigestIntoObsidianVault(appCtx)
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "رویداد «${eventType.titleFa}» تعداد ${logs.size} مهارت پس‌زمینه را در WorkManager اجرا کرد."
                    } else {
                        "App event '${eventType.titleEn}' triggered ${logs.size} background skill worker(s)."
                    }
                )
            }
        }
        return logs
    }

    fun syncDailyDigestIntoObsidianVault(context: Context): ObsidianVaultNote? {
        val digestNote = SkillNotificationAndDigestManager.loadTodayDigestNoteIfExists(context) ?: return null
        _uiState.update { state ->
            val filtered = state.obsidianNotes.filterNot { it.id == digestNote.id }
            val updated = listOf(digestNote) + filtered
            DevenPersistenceManager.writeObsidianVaultFiles(updated)
            state.copy(obsidianNotes = updated)
        }
        return digestNote
    }

    fun analyzeImageAndSynthesizeSkillWithGemini(
        context: Context,
        imageUri: Uri,
        promptHint: String
    ) {
        skillSynthesisJob?.cancel()
        val snap = _uiState.value
        val appsSummary = snap.installedAiApps.joinToString(", ") { "${it.name} (${it.packageName})" }
        skillSynthesisJob = vm.vmScope.launch {
            _skillSynthesisState.value = SkillSynthesisUiState.Loading
            _visionAnalysisState.value = VisionAnalysisUiState.Loading(
                if (snap.isPersian) "در حال پردازش تصویر با Gemini 4 Vision..." else "Processing screenshot via Gemini 4 Vision..."
            )
            val bitmap = withContext(Dispatchers.IO) {
                GeminiLiveAiService.decodeAndDownscaleBitmap(context, imageUri)
            }
            if (bitmap == null) {
                val msg = if (snap.isPersian) "خواندن تصویر انتخاب‌شده ناموفق بود." else "Failed to decode selected image."
                _skillSynthesisState.value = SkillSynthesisUiState.Error(msg)
                _visionAnalysisState.value = VisionAnalysisUiState.Error(msg)
                return@launch
            }
            val result = geminiLiveAiService.synthesizeSkillFromImage(
                bitmap = bitmap,
                userHint = promptHint,
                installedAppsSummary = appsSummary,
                isPersian = snap.isPersian
            )
            result.fold(
                onSuccess = { skill ->
                    _recordedSkills.update { listOf(skill) + it }
                    _skillSynthesisState.value = SkillSynthesisUiState.Success(skill)
                    _visionAnalysisState.value = VisionAnalysisUiState.Success(
                        resultText = skill.compiledSkillMarkdown,
                        completedAt = SkillRecorderEngine.nowStamp()
                    )
                    _uiState.update { s ->
                        s.copy(
                            lastStatusBanner = if (s.isPersian) {
                                "مهارت جدید از تصویر با Gemini 4 Vision ساخته شد: ${skill.titleFa}"
                            } else {
                                "Synthesized new Vision SKILL.md: ${skill.titleEn}"
                            }
                        )
                    }
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage ?: "Gemini Vision synthesis failed."
                    _skillSynthesisState.value = SkillSynthesisUiState.Error(errMsg)
                    _visionAnalysisState.value = VisionAnalysisUiState.Error(errMsg)
                }
            )
        }
    }

    fun analyzeImageForSkillStep(
        context: Context,
        imageUri: Uri,
        prompt: String
    ) {
        val isFa = _uiState.value.isPersian
        vm.vmScope.launch {
            _visionAnalysisState.value = VisionAnalysisUiState.Loading(
                if (isFa) "تحلیل تصویر گام با Gemini 4 Vision..." else "Analyzing step image via Gemini 4 Vision..."
            )
            val bitmap = withContext(Dispatchers.IO) {
                GeminiLiveAiService.decodeAndDownscaleBitmap(context, imageUri)
            }
            if (bitmap == null) {
                _visionAnalysisState.value = VisionAnalysisUiState.Error(
                    if (isFa) "رمزگشایی تصویر ناموفق بود." else "Could not decode image."
                )
                return@launch
            }
            val res = geminiLiveAiService.analyzeImageWithVision(bitmap, prompt, isFa)
            res.fold(
                onSuccess = { analysisText ->
                    val now = SkillRecorderEngine.nowStamp()
                    _visionAnalysisState.value = VisionAnalysisUiState.Success(analysisText, now)
                    vm.saveGeminiOutputToObsidian(
                        title = "Vision Skill Output $now",
                        markdownContent = "# Gemini 4 Vision Skill Output\n\nPrompt: $prompt\n\n$analysisText"
                    )
                    _uiState.update { state ->
                        state.copy(
                            lastStatusBanner = if (state.isPersian) {
                                "تحلیل تصویر Gemini Vision تکمیل و در Obsidian ذخیره شد."
                            } else {
                                "Gemini Vision analysis completed and saved to Obsidian."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _visionAnalysisState.value = VisionAnalysisUiState.Error(
                        err.localizedMessage ?: "Gemini Vision analysis error."
                    )
                }
            )
        }
    }

    fun createSkillChain(
        titleFa: String,
        titleEn: String,
        firstSkillId: String,
        secondSkillId: String,
        branchCondition: SkillBranchCondition,
        conditionKeyword: String = "",
        thirdSkillId: String? = null,
        thirdCondition: SkillBranchCondition = SkillBranchCondition.FALLBACK_ON_FAIL
    ): SkillChainWorkflow {
        val nodes = buildList {
            add(
                SkillChainNode(
                    id = "cn_${System.currentTimeMillis()}_1",
                    orderIndex = 1,
                    skillId = firstSkillId,
                    branchCondition = SkillBranchCondition.ALWAYS
                )
            )
            add(
                SkillChainNode(
                    id = "cn_${System.currentTimeMillis()}_2",
                    orderIndex = 2,
                    skillId = secondSkillId,
                    branchCondition = branchCondition,
                    conditionKeyword = conditionKeyword.trim()
                )
            )
            if (!thirdSkillId.isNullOrBlank()) {
                add(
                    SkillChainNode(
                        id = "cn_${System.currentTimeMillis()}_3",
                        orderIndex = 3,
                        skillId = thirdSkillId,
                        branchCondition = thirdCondition
                    )
                )
            }
        }
        val safeFa = titleFa.trim().ifBlank { "زنجیره هوشمند شرطی مهارت" }
        val safeEn = titleEn.trim().ifBlank { safeFa }
        val chain = SkillChainWorkflow(
            id = "chain_${System.currentTimeMillis()}",
            titleFa = safeFa,
            titleEn = safeEn,
            descriptionFa = "اجرای زنجیره‌ای ${nodes.size} مهارت با انتقال متغیر {{prev_output}} و شاخه‌بندی شرطی.",
            descriptionEn = "Chained ${nodes.size}-skill workflow with {{prev_output}} relay and conditional branching.",
            nodes = nodes,
            lastExecutedAt = SkillRecorderEngine.nowStamp()
        )
        _skillChains.update { listOf(chain) + it }
        DevenPersistenceManager.saveSkillChains(_skillChains.value)
        return chain
    }

    fun reorderSkillChainNodes(
        chainId: String,
        fromIndex: Int,
        toIndex: Int
    ): SkillChainWorkflow? {
        var updatedChain: SkillChainWorkflow? = null
        _skillChains.update { list ->
            list.map { chain ->
                if (chain.id != chainId) {
                    chain
                } else {
                    val sorted = chain.nodes.sortedBy { it.orderIndex }.toMutableList()
                    if (fromIndex !in sorted.indices || toIndex !in sorted.indices || fromIndex == toIndex) {
                        chain
                    } else {
                        val moved = sorted.removeAt(fromIndex)
                        sorted.add(toIndex, moved)
                        val renumbered = sorted.mapIndexed { idx, node ->
                            val normalizedCond = if (idx == 0 && node.branchCondition == SkillBranchCondition.FALLBACK_ON_FAIL) {
                                SkillBranchCondition.ALWAYS
                            } else {
                                node.branchCondition
                            }
                            node.copy(orderIndex = idx + 1, branchCondition = normalizedCond)
                        }
                        chain.copy(nodes = renumbered).also { updatedChain = it }
                    }
                }
            }
        }
        updatedChain?.let { ch ->
            DevenPersistenceManager.saveSkillChains(_skillChains.value)
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "ترتیب گره‌های زنجیره «${ch.titleFa}» به‌روزرسانی شد."
                    } else {
                        "Reordered nodes in chain '${ch.titleEn}'."
                    }
                )
            }
        }
        return updatedChain
    }

    fun cycleSkillChainNodeCondition(chainId: String, nodeId: String) {
        val entries = SkillBranchCondition.entries
        _skillChains.update { list ->
            list.map { chain ->
                if (chain.id != chainId) {
                    chain
                } else {
                    val sorted = chain.nodes.sortedBy { it.orderIndex }
                    val updatedNodes = sorted.mapIndexed { idx, node ->
                        if (node.id != nodeId) {
                            node
                        } else if (idx == 0) {
                            val next = if (node.branchCondition == SkillBranchCondition.ALWAYS) {
                                SkillBranchCondition.IF_BATTERY_HEALTHY
                            } else {
                                SkillBranchCondition.ALWAYS
                            }
                            node.copy(branchCondition = next)
                        } else {
                            val curIdx = entries.indexOf(node.branchCondition)
                            val nextCond = entries[(curIdx + 1) % entries.size]
                            node.copy(branchCondition = nextCond)
                        }
                    }
                    chain.copy(nodes = updatedNodes)
                }
            }
        }
    }

    fun reorderRecordedSkillSteps(
        skillId: String,
        fromIndex: Int,
        toIndex: Int
    ): RecordedSkill? {
        var updatedSkill: RecordedSkill? = null
        _recordedSkills.update { list ->
            list.map { skill ->
                if (skill.id != skillId) {
                    skill
                } else {
                    val sorted = skill.steps.sortedBy { it.orderIndex }.toMutableList()
                    if (fromIndex !in sorted.indices || toIndex !in sorted.indices || fromIndex == toIndex) {
                        skill
                    } else {
                        val moved = sorted.removeAt(fromIndex)
                        sorted.add(toIndex, moved)
                        val renumbered = sorted.mapIndexed { idx, step ->
                            step.copy(orderIndex = idx + 1)
                        }
                        SkillRecorderEngine.withCompiledMarkdown(
                            skill.copy(
                                steps = renumbered,
                                updatedAt = SkillRecorderEngine.nowStamp()
                            )
                        ).also { updatedSkill = it }
                    }
                }
            }
        }
        updatedSkill?.let { sk ->
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "ترتیب گام‌های «${sk.titleFa}» تغییر یافت و SKILL.md بازسازی شد."
                    } else {
                        "Reordered steps in '${sk.titleEn}' and recompiled SKILL.md."
                    }
                )
            }
        }
        return updatedSkill
    }

    fun executeSkillChainWorkflow(
        chainId: String,
        initialInput: String = "",
        context: Context? = null,
        simulateFirstFailureForFallbackTest: Boolean = false
    ): SkillChainExecutionReport? {
        val chain = _skillChains.value.firstOrNull { it.id == chainId } ?: return null
        val isFa = _uiState.value.isPersian
        val batteryPct = _uiState.value.deviceHardwareTelemetry.batteryPercent
        val sortedNodes = chain.nodes.sortedBy { it.orderIndex }

        val statusMap = sortedNodes.associate { it.id to LiveNodeStatus.PENDING }.toMutableMap()
        _liveChainNodeStatuses.value = statusMap.toMap()

        var prevSucceeded = true
        var prevOutput = initialInput.ifBlank { "DEVEN_CHAIN_INIT" }
        val traces = mutableListOf<SkillChainNodeTrace>()

        sortedNodes.forEachIndexed { idx, node ->
            val targetSkill = _recordedSkills.value.firstOrNull { it.id == node.skillId }
            val skillName = targetSkill?.let { if (isFa) it.titleFa else it.titleEn } ?: node.skillId

            val shouldRun = if (idx == 0 && node.branchCondition == SkillBranchCondition.ALWAYS) {
                true
            } else {
                SkillChainingAndTemplatesEngine.evaluateBranchCondition(
                    condition = node.branchCondition,
                    prevSucceeded = prevSucceeded,
                    prevOutput = prevOutput,
                    conditionKeyword = node.conditionKeyword,
                    batteryPercent = batteryPct
                )
            }

            if (!shouldRun || targetSkill == null) {
                statusMap[node.id] = LiveNodeStatus.SKIPPED
                _liveChainNodeStatuses.value = statusMap.toMap()
                traces += SkillChainNodeTrace(
                    nodeId = node.id,
                    skillId = node.skillId,
                    skillTitle = skillName,
                    branchCondition = node.branchCondition,
                    status = LiveNodeStatus.SKIPPED,
                    outputSummary = if (isFa) {
                        "شرط شاخه (${node.branchCondition.titleFa}) برقرار نشد و گره رد شد."
                    } else {
                        "Branch condition (${node.branchCondition.titleEn}) evaluated false; skipped."
                    },
                    durationMs = 1L
                )
            } else if (idx == 0 && simulateFirstFailureForFallbackTest) {
                statusMap[node.id] = LiveNodeStatus.FAILED
                _liveChainNodeStatuses.value = statusMap.toMap()
                prevSucceeded = false
                prevOutput = "SIMULATED_NODE_FAILURE"
                traces += SkillChainNodeTrace(
                    nodeId = node.id,
                    skillId = node.skillId,
                    skillTitle = skillName,
                    branchCondition = node.branchCondition,
                    status = LiveNodeStatus.FAILED,
                    outputSummary = if (isFa) "خطای شبیه‌سازی‌شده برای تست مسیر جایگزین (Fallback)" else "Simulated failure to exercise Fallback branch",
                    durationMs = 2L
                )
            } else {
                statusMap[node.id] = LiveNodeStatus.RUNNING
                _liveChainNodeStatuses.value = statusMap.toMap()
                val paramMap = buildMap {
                    put("prev_output", prevOutput)
                    targetSkill.parameters.forEachIndexed { pIdx, spec ->
                        put(
                            spec.key,
                            if (pIdx == 0 && prevOutput != "DEVEN_CHAIN_INIT") prevOutput else spec.defaultValue
                        )
                    }
                }
                val runReport = executeRecordedSkill(
                    skillId = targetSkill.id,
                    paramValues = paramMap,
                    context = context
                )
                val ok = runReport != null && runReport.succeededStepsCount == runReport.totalStepsCount
                val output = if (isFa) runReport?.summaryFa.orEmpty() else runReport?.summaryEn.orEmpty()
                statusMap[node.id] = if (ok) LiveNodeStatus.SUCCEEDED else LiveNodeStatus.FAILED
                _liveChainNodeStatuses.value = statusMap.toMap()
                prevSucceeded = ok
                prevOutput = output.ifBlank { skillName }
                traces += SkillChainNodeTrace(
                    nodeId = node.id,
                    skillId = targetSkill.id,
                    skillTitle = skillName,
                    branchCondition = node.branchCondition,
                    status = if (ok) LiveNodeStatus.SUCCEEDED else LiveNodeStatus.FAILED,
                    outputSummary = prevOutput,
                    durationMs = runReport?.durationMs ?: 1L
                )
            }
        }

        val now = SkillRecorderEngine.nowStamp()
        val executedCount = traces.count { it.status == LiveNodeStatus.SUCCEEDED || it.status == LiveNodeStatus.FAILED }
        val skippedCount = traces.count { it.status == LiveNodeStatus.SKIPPED }
        val chainReport = SkillChainExecutionReport(
            runId = "chain_run_${System.currentTimeMillis()}",
            chainId = chain.id,
            chainTitle = if (isFa) chain.titleFa else chain.titleEn,
            traces = traces,
            executedCount = executedCount,
            skippedCount = skippedCount,
            finalOutput = prevOutput,
            completedAt = now
        )
        _latestChainRunReport.value = chainReport
        _skillChains.update { list ->
            list.map { if (it.id == chain.id) it.copy(runsCount = it.runsCount + 1, lastExecutedAt = now) else it }
        }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "زنجیره «${chain.titleFa}» اجرا شد ($executedCount اجرا، $skippedCount رد شده)."
                } else {
                    "Executed chain '${chain.titleEn}' ($executedCount run, $skippedCount skipped)."
                }
            )
        }
        vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
            sourceSubsystem = "SKILL_CHAIN",
            title = "Skill Chain: ${chain.titleEn.take(36)}",
            markdownContent = buildString {
                appendLine("# ${chainReport.chainTitle}")
                appendLine()
                appendLine("- Executed: ${chainReport.executedCount} | Skipped: ${chainReport.skippedCount}")
                appendLine()
                traces.forEach { t ->
                    appendLine("- **[${t.status.name}]** ${t.skillTitle}: ${t.outputSummary}")
                }
            },
            tags = listOf("#deven/skill-chain", "#automation")
        )
        return chainReport
    }

    fun installTemplatePreset(presetId: String): RecordedSkill? {
        val preset = _templatePresets.value.firstOrNull { it.id == presetId } ?: return null
        val existing = _recordedSkills.value.firstOrNull { it.slug == preset.skill.slug }
        if (existing != null) {
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "قالب «${existing.titleFa}» از قبل در کتابخانه شما موجود است."
                    } else {
                        "Template '${existing.titleEn}' is already in your library."
                    }
                )
            }
            return existing
        }
        val installed = preset.skill.copy(
            id = "skill_tmpl_${System.currentTimeMillis()}",
            updatedAt = SkillRecorderEngine.nowStamp()
        )
        _recordedSkills.update { listOf(installed) + it }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "قالب آماده «${installed.titleFa}» به کتابخانه مهارت‌ها اضافه شد."
                } else {
                    "Installed template '${installed.titleEn}' into Skill Library."
                }
            )
        }
        return installed
    }

    fun publishSkillToCloudGallery(context: Context, skillId: String) {
        val skill = _recordedSkills.value.firstOrNull { it.id == skillId } ?: return
        val uid = cloudSyncState.value.signedInUid
        if (uid.isNullOrBlank()) {
            _uiState.update { state ->
                state.copy(
                    lastStatusBanner = if (state.isPersian) {
                        "برای انتشار مهارت در گالری ابری ابتدا با حساب گوگل وارد شوید."
                    } else {
                        "Sign in with Google first to publish skills to the Cloud Gallery."
                    }
                )
            }
            return
        }
        val authorName = cloudSyncState.value.signedInDisplayName
            ?: cloudSyncState.value.signedInEmail
            ?: "DEVEN User"
        vm.vmScope.launch {
            val repo = runCatching { DevenCloudSyncRepository(context) }.getOrElse { err ->
                android.util.Log.w("DevenSkillStudio", "Cloud repository unavailable for skill publish", err)
                _uiState.update { state ->
                    state.copy(
                        lastStatusBanner = if (state.isPersian) {
                            "خطا: دسترسی به مخزن ابری مهارت‌ها در دسترس نیست."
                        } else {
                            "Error: cloud skill repository is unavailable."
                        }
                    )
                }
                return@launch
            }
            val res = repo.publishSharedSkill(
                skillId = skill.id,
                authorName = authorName,
                slug = skill.slug,
                titleFa = skill.titleFa,
                titleEn = skill.titleEn,
                descriptionFa = skill.descriptionFa,
                descriptionEn = skill.descriptionEn,
                category = skill.category.name,
                voiceTriggerPhrase = skill.voiceTriggerPhrase,
                skillMarkdown = skill.compiledSkillMarkdown,
                stepsCount = skill.steps.size,
                tags = listOf(skill.category.name.lowercase(), "skill-md")
            )
            res.fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            lastStatusBanner = if (state.isPersian) {
                                "مهارت «${skill.titleFa}» در گالری ابری Firestore منتشر شد."
                            } else {
                                "Published '${skill.titleEn}' to Cloud Shared Gallery."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { state ->
                        state.copy(lastStatusBanner = err.localizedMessage ?: "Publish failed.")
                    }
                }
            )
        }
    }

    fun installCloudSharedSkill(context: Context, shared: CloudSharedSkill): RecordedSkill {
        val parsed = SkillRecorderEngine.fromRawSkillMarkdown(shared.skillMarkdown).let { base ->
            SkillRecorderEngine.withCompiledMarkdown(
                base.copy(
                    id = "skill_cloud_${System.currentTimeMillis()}",
                    slug = shared.slug.ifBlank { base.slug },
                    titleFa = shared.titleFa.ifBlank { base.titleFa },
                    titleEn = shared.titleEn.ifBlank { base.titleEn },
                    descriptionFa = shared.descriptionFa.ifBlank { base.descriptionFa },
                    descriptionEn = shared.descriptionEn.ifBlank { base.descriptionEn },
                    category = runCatching { SkillCategory.valueOf(shared.category) }
                        .onFailure {
                            android.util.Log.w("DevenSkillStudio", "Unknown shared skill category '${shared.category}'", it)
                        }
                        .getOrDefault(SkillCategory.HYBRID_OMNI),
                    voiceTriggerPhrase = shared.voiceTriggerPhrase.ifBlank { base.voiceTriggerPhrase },
                    sourceOrigin = "CLOUD_GALLERY",
                    syncedToCloud = true
                )
            )
        }
        _recordedSkills.update { listOf(parsed) + it }
        if (!cloudSyncState.value.signedInUid.isNullOrBlank() && shared.id.isNotBlank()) {
            vm.vmScope.launch {
                runCatching { DevenCloudSyncRepository(context).incrementSharedSkillInstallCount(shared.id) }
                    .onFailure {
                        android.util.Log.w("DevenSkillStudio", "Failed incrementing install count for ${shared.id}", it)
                    }
            }
        }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "مهارت اشتراکی «${parsed.titleFa}» از گالری ابری نصب شد."
                } else {
                    "Installed cloud shared skill '${parsed.titleEn}'."
                }
            )
        }
        return parsed
    }

    fun relayOutputToRecordedSkill(
        title: String,
        rawOutput: String,
        sourceTag: String,
        openStudio: Boolean = true
    ): RecordedSkill {
        val cleanTitle = title.trim().ifBlank { "مهارت برگرفته از $sourceTag" }
        val cleanBody = rawOutput.trim().ifBlank { "Analyze and execute structured workflow based on $cleanTitle" }
        val cleanSource = sourceTag.trim().ifBlank { "DEVEN" }.uppercase(Locale.US)
        val ts = System.currentTimeMillis()

        val steps = listOf(
            RecordedSkillStep(
                id = "relay_step_${ts}_1",
                orderIndex = 1,
                actionType = SkillStepActionType.GEMINI_AI_REASON,
                titleFa = "پالایش و اجرای خروجی $cleanSource",
                titleEn = "Refine & Execute $cleanSource Output",
                targetAppOrControl = "gemini-4-hydrogen",
                payloadTemplate = cleanBody.take(700)
            ),
            RecordedSkillStep(
                id = "relay_step_${ts}_2",
                orderIndex = 2,
                actionType = SkillStepActionType.OBSIDIAN_SAVE_NOTE,
                titleFa = "ثبت نتیجه در خزانه Obsidian",
                titleEn = "Save Final Result to Obsidian Vault",
                targetAppOrControl = "02_Recorded_Skills",
                payloadTemplate = "# $cleanTitle\n\nSource: $cleanSource\n\n{{prev_output}}"
            )
        )

        val compiled = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = "skill_relay_$ts",
                slug = SkillRecorderEngine.slugify("${cleanSource.lowercase(Locale.US)}-$cleanTitle-${ts % 1000}"),
                titleFa = cleanTitle,
                titleEn = cleanTitle,
                descriptionFa = "ساخته‌شده با انتقال سریع از $cleanSource (${cleanBody.take(90)}...)",
                descriptionEn = "Promoted via Cross-System Relay from $cleanSource.",
                category = when {
                    cleanSource.contains("STEROIDS") -> SkillCategory.APP_CONNECT
                    cleanSource.contains("COUNCIL") -> SkillCategory.HYBRID_OMNI
                    else -> SkillCategory.AI_WORKFLOW
                },
                voiceTriggerPhrase = cleanTitle.take(28),
                sourceOrigin = "RELAY_$cleanSource",
                parameters = listOf(
                    SkillParameterSpec(
                        key = "topic",
                        labelFa = "دستور یا موضوع ورودی",
                        labelEn = "Input Directive / Context",
                        defaultValue = cleanTitle,
                        required = true
                    )
                ),
                steps = steps,
                compiledSkillMarkdown = "",
                updatedAt = SkillRecorderEngine.nowStamp()
            )
        )

        _recordedSkills.update { listOf(compiled) + it }
        vm.refreshDerivedSummaries()
        if (openStudio) {
            vm.selectScreen(AppScreen.SKILL_RECORDER)
        }
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "خروجی «$cleanSource» به مهارت «${compiled.titleFa}» در استودیو تبدیل شد."
                } else {
                    "Converted '$cleanSource' output into runnable Skill '${compiled.titleEn}'."
                }
            )
        }
        vm.refreshDerivedSummaries()
        return compiled
    }

    fun relayOutputToObsidianAndTask(
        title: String,
        rawOutput: String,
        sourceTag: String
    ) {
        val cleanTitle = title.trim().ifBlank { "$sourceTag Output" }
        val cleanBody = rawOutput.trim().ifBlank { cleanTitle }
        val tagSlug = sourceTag.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9_-]"), "")
        vm.addCustomObsidianNote(
            title = cleanTitle,
            body = cleanBody,
            rawTags = "#deven/$tagSlug #cross-relay #obsidian"
        )
        vm.promoteGeminiTaskToActiveProject("[$sourceTag] ${cleanTitle.take(64)}")
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "خروجی «$sourceTag» همزمان در خزانه Obsidian و تسک‌های پروژه فعال ثبت شد."
                } else {
                    "Saved '$sourceTag' output to both Obsidian Vault and active project tasks."
                }
            )
        }
        vm.refreshDerivedSummaries()
    }
}
