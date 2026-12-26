package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.RoundtableAgreementDelta
import com.example.models.RoundtableContribution
import com.example.models.RoundtablePhaseState
import com.example.models.RoundtableRunState
import com.example.models.RoundtableSavedSessionRecord
import com.example.models.RoundtableSessionState
import com.example.ui.components.RoundtableCircularDiagramCard
import com.example.ui.components.RoundtableControlDock
import com.example.ui.components.RoundtableFourPhaseStepperCard
import com.example.ui.components.VoidemEmptyState
import com.example.ui.components.VoidemScreenGuideBanner
import com.example.ui.components.roundtablePhaseStatusColor
import com.example.ui.components.roundtableSeatAccent
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemInfo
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
import com.example.viewmodel.MainViewModel

@Composable
fun RoundtableDeliberationDashboardScreen(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val session by viewModel.roundtableState.collectAsStateWithLifecycle()
    val isPersian = uiState.isPersian
    val isDarkTheme = uiState.isDarkTheme
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val onCopyVerdict: () -> Unit = {
        val md = viewModel.buildRoundtableConsensusMarkdown()
        clipboard.setText(AnnotatedString(md))
        Toast.makeText(
            context,
            if (isPersian) "گزارش اجماع میزگرد در کلیپ‌بورد کپی شد." else "Roundtable consensus report copied.",
            Toast.LENGTH_SHORT
        ).show()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("roundtable_dashboard_screen")
    ) {
        val isWideTwoPane = maxWidth >= 760.dp

        if (isWideTwoPane) {
            // Adaptive Tablet / Foldable Two-Pane Layout
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "rt_wide_banner") {
                        RoundtableHeaderBanner(isPersian = isPersian)
                    }
                    item(key = "rt_wide_composer") {
                        RoundtableTopicAndAgentsCard(
                            session = session,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onTopicChange = viewModel::updateRoundtableTopic,
                            onToggleSeat = viewModel::toggleRoundtableAgentSeat
                        )
                    }
                    item(key = "rt_wide_diagram") {
                        RoundtableCircularDiagramCard(
                            session = session,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onSelectAgent = viewModel::selectRoundtableAgentFilter
                        )
                    }
                    item(key = "rt_wide_controls") {
                        RoundtableControlDock(
                            session = session,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onStartOrPause = viewModel::startOrResumeRoundtable,
                            onStepNext = viewModel::stepNextRoundtablePhase,
                            onRetry = viewModel::retryCurrentRoundtablePhase,
                            onReset = viewModel::resetRoundtableSession
                        )
                    }
                    if (session.savedHistory.isNotEmpty()) {
                        item(key = "rt_wide_history") {
                            RoundtableHistoryStripCard(
                                history = session.savedHistory,
                                isPersian = isPersian,
                                isDarkTheme = isDarkTheme,
                                onLoadSession = viewModel::loadRoundtableHistorySession,
                                onDeleteSession = viewModel::deleteRoundtableHistorySession
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "rt_wide_stepper") {
                        RoundtableFourPhaseStepperCard(
                            phases = session.phases,
                            selectedPhaseIndex = session.selectedInspectedPhaseIndex,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onSelectPhase = viewModel::selectRoundtableInspectedPhase
                        )
                    }
                    if (session.finalVerdict.isNotBlank()) {
                        item(key = "rt_wide_consensus") {
                            RoundtableFinalConsensusCard(
                                session = session,
                                isPersian = isPersian,
                                isDarkTheme = isDarkTheme,
                                onCopy = onCopyVerdict,
                                onSaveToVault = viewModel::saveRoundtableConsensusToVault,
                                onCreateTasks = viewModel::convertRoundtableNextStepsToTasks
                            )
                        }
                    }
                    item(key = "rt_wide_inspector") {
                        RoundtablePhaseOutputInspector(
                            session = session,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onClearAgentFilter = { viewModel.selectRoundtableAgentFilter(null) }
                        )
                    }
                }
            }
        } else {
            // Mobile-First Vertical Scroll Layout
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("roundtable_dashboard_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "rt_banner") {
                    RoundtableHeaderBanner(isPersian = isPersian)
                }
                item(key = "rt_composer") {
                    RoundtableTopicAndAgentsCard(
                        session = session,
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme,
                        onTopicChange = viewModel::updateRoundtableTopic,
                        onToggleSeat = viewModel::toggleRoundtableAgentSeat
                    )
                }
                item(key = "rt_diagram") {
                    RoundtableCircularDiagramCard(
                        session = session,
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme,
                        onSelectAgent = viewModel::selectRoundtableAgentFilter
                    )
                }
                item(key = "rt_controls") {
                    RoundtableControlDock(
                        session = session,
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme,
                        onStartOrPause = viewModel::startOrResumeRoundtable,
                        onStepNext = viewModel::stepNextRoundtablePhase,
                        onRetry = viewModel::retryCurrentRoundtablePhase,
                        onReset = viewModel::resetRoundtableSession
                    )
                }
                item(key = "rt_stepper") {
                    RoundtableFourPhaseStepperCard(
                        phases = session.phases,
                        selectedPhaseIndex = session.selectedInspectedPhaseIndex,
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme,
                        onSelectPhase = viewModel::selectRoundtableInspectedPhase
                    )
                }
                if (session.finalVerdict.isNotBlank()) {
                    item(key = "rt_consensus") {
                        RoundtableFinalConsensusCard(
                            session = session,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onCopy = onCopyVerdict,
                            onSaveToVault = viewModel::saveRoundtableConsensusToVault,
                            onCreateTasks = viewModel::convertRoundtableNextStepsToTasks
                        )
                    }
                }
                item(key = "rt_inspector") {
                    RoundtablePhaseOutputInspector(
                        session = session,
                        isPersian = isPersian,
                        isDarkTheme = isDarkTheme,
                        onClearAgentFilter = { viewModel.selectRoundtableAgentFilter(null) }
                    )
                }
                if (session.savedHistory.isNotEmpty()) {
                    item(key = "rt_history") {
                        RoundtableHistoryStripCard(
                            history = session.savedHistory,
                            isPersian = isPersian,
                            isDarkTheme = isDarkTheme,
                            onLoadSession = viewModel::loadRoundtableHistorySession,
                            onDeleteSession = viewModel::deleteRoundtableHistorySession
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundtableHeaderBanner(isPersian: Boolean) {
    VoidemScreenGuideBanner(
        titleFa = "داشبورد میزگرد ۴ مرحله‌ای هوش مصنوعی",
        titleEn = "4-Phase AI Roundtable Dashboard",
        subtitleFa = "پیشنهاد اولیه ← نقد متقابل ← حل اختلاف ← اجماع نهایی؛ روند هم‌اندیشی عامل‌ها را زنده پایش و کنترل کنید.",
        subtitleEn = "Proposal -> Cross-Critique -> Resolution -> Final Consensus with live agent telemetry & full controls.",
        isPersian = isPersian,
        accentColor = VoidemPrimaryAccent,
        icon = Icons.Default.Groups
    )
}

@Composable
private fun RoundtableTopicAndAgentsCard(
    session: RoundtableSessionState,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onTopicChange: (String) -> Unit,
    onToggleSeat: (String) -> Unit
) {
    val starterTopics = remember(isPersian) { RoundtableSessionState.starterTopics(isPersian) }
    val isRunning = session.runState == RoundtableRunState.RUNNING

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = session.topic,
                onValueChange = onTopicChange,
                enabled = !isRunning,
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("roundtable_topic_input"),
                textStyle = TextStyle(
                    color = VoidemPrimaryText,
                    fontSize = 13.5.sp,
                    fontFamily = AppFontFamily
                ),
                placeholder = {
                    Text(
                        text = if (isPersian) {
                            "موضوع یا چالش مورد بحث در میزگرد ۴ مرحله‌ای را بنویسید..."
                        } else {
                            "Enter a decision, architecture challenge, or strategy to deliberate..."
                        },
                        color = VoidemMutedText,
                        fontSize = 12.5.sp,
                        fontFamily = AppFontFamily
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VoidemPrimaryAccent,
                    unfocusedBorderColor = VoidemBorderSubtle,
                    focusedContainerColor = VoidemSurfaceElevated.copy(alpha = 0.45f),
                    unfocusedContainerColor = VoidemSurfaceElevated.copy(alpha = 0.45f)
                )
            )

            // Quick 1-tap Starter Prompts
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(starterTopics, key = { it }) { starter ->
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isRunning) { onTopicChange(starter) },
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated
                    ) {
                        Text(
                            text = starter,
                            color = VoidemSecondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 11.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Participating AI Agent Seat Toggles
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isPersian) {
                        "عامل‌های حاضر در میزگرد (${session.enabledAgents.size}/${session.agents.size})"
                    } else {
                        "Seated AI Agents (${session.enabledAgents.size}/${session.agents.size})"
                    },
                    color = VoidemSecondaryText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFontFamily
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(session.agents, key = { it.id }) { seat ->
                        val accent = roundtableSeatAccent(seat.accentIndex)
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isRunning) { onToggleSeat(seat.id) }
                                .testTag("roundtable_toggle_${seat.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (seat.isEnabled) accent.copy(alpha = 0.14f) else VoidemSurfaceElevated,
                            border = if (seat.isEnabled) BorderStroke(1.dp, accent.copy(alpha = 0.5f)) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (seat.isEnabled) accent else VoidemMutedText.copy(alpha = 0.4f))
                                )
                                Text(
                                    text = if (isPersian) seat.nameFa else seat.nameEn,
                                    color = if (seat.isEnabled) VoidemPrimaryText else VoidemMutedText,
                                    fontSize = 12.sp,
                                    fontWeight = if (seat.isEnabled) FontWeight.SemiBold else FontWeight.Normal,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundtablePhaseOutputInspector(
    session: RoundtableSessionState,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onClearAgentFilter: () -> Unit
) {
    val inspectedPhase = session.inspectedPhase
    val selectedSeat = remember(session.agents, session.selectedAgentId) {
        session.agents.firstOrNull { it.id == session.selectedAgentId }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("roundtable_phase_inspector"),
        shape = RoundedCornerShape(22.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) {
                            "جزئیات مرحله ${inspectedPhase.phase.phaseNumber}: ${inspectedPhase.phase.titleFa}"
                        } else {
                            "Phase ${inspectedPhase.phase.phaseNumber} Inspector: ${inspectedPhase.phase.titleEn}"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) inspectedPhase.phase.subtitleFa else inspectedPhase.phase.subtitleEn,
                        color = VoidemSecondaryText,
                        fontSize = 11.5.sp,
                        fontFamily = AppFontFamily
                    )
                }

                if (selectedSeat != null) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onClearAgentFilter)
                            .testTag("roundtable_clear_agent_filter"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemInfo.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isPersian) selectedSeat.nameFa else selectedSeat.nameEn,
                                color = VoidemInfo,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isPersian) "حذف فیلتر عامل" else "Clear agent filter",
                                tint = VoidemInfo,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = inspectedPhase to session.selectedAgentId,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "roundtable_inspector_content"
            ) { (phaseState: RoundtablePhaseState, agentFilterId: String?) ->
                val filtered = remember(phaseState.contributions, agentFilterId) {
                    if (agentFilterId == null) phaseState.contributions
                    else phaseState.contributions.filter {
                        it.agentId == agentFilterId || it.targetAgentId == agentFilterId
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (phaseState.phaseSummary.isNotBlank()) {
                        val phaseAccent = roundtablePhaseStatusColor(phaseState.status)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = phaseAccent.copy(alpha = 0.10f)
                        ) {
                            Text(
                                text = phaseState.phaseSummary,
                                color = VoidemPrimaryText,
                                fontSize = 12.5.sp,
                                lineHeight = 20.sp,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        VoidemEmptyState(
                            icon = Icons.Default.Forum,
                            title = if (isPersian) {
                                if (agentFilterId != null) {
                                    "دیدگاهی برای این عامل در این مرحله ثبت نشده"
                                } else {
                                    "این مرحله هنوز اجرا نشده است"
                                }
                            } else {
                                if (agentFilterId != null) {
                                    "No contributions for this agent in this phase"
                                } else {
                                    "This phase has not executed yet"
                                }
                            },
                            subtitle = if (isPersian) {
                                "موضوعی وارد کرده و «شروع میزگرد» یا «گام بعدی» را بزنید تا دیدگاه عامل‌ها اینجا ظاهر شود."
                            } else {
                                "Enter a topic and tap Start or Step to watch each AI agent contribute in real time."
                            }
                        )
                    } else {
                        filtered.forEach { contrib ->
                            RoundtableContributionCard(
                                contribution = contrib,
                                isPersian = isPersian,
                                isDarkTheme = isDarkTheme
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundtableContributionCard(
    contribution: RoundtableContribution,
    isPersian: Boolean,
    isDarkTheme: Boolean
) {
    val deltaColor: Color = when (contribution.agreementDelta) {
        RoundtableAgreementDelta.ALIGN -> VoidemSuccess
        RoundtableAgreementDelta.CHALLENGE -> VoidemSecondaryAccent
        RoundtableAgreementDelta.SYNTHESIZE -> VoidemNeonCyan
        RoundtableAgreementDelta.NEUTRAL -> VoidemPrimaryAccent
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("roundtable_contrib_${contribution.agentId}"),
        shape = RoundedCornerShape(16.dp),
        color = VoidemSurfaceElevated,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = deltaColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = contribution.roleBadge,
                            color = deltaColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = contribution.agentName,
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!contribution.targetAgentName.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = VoidemMutedText,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = contribution.targetAgentName,
                            color = deltaColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = deltaColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = if (isPersian) contribution.agreementDelta.labelFa else contribution.agreementDelta.labelEn,
                            color = deltaColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${contribution.confidencePercent}%",
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            Text(
                text = contribution.headline,
                color = VoidemPrimaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = AppFontFamily
            )
            Text(
                text = contribution.argumentBody,
                color = VoidemSecondaryText,
                fontSize = 12.5.sp,
                lineHeight = 20.sp,
                fontFamily = AppFontFamily
            )
        }
    }
}

@Composable
private fun RoundtableFinalConsensusCard(
    session: RoundtableSessionState,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onCopy: () -> Unit,
    onSaveToVault: () -> Unit,
    onCreateTasks: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("roundtable_final_consensus_card"),
        shape = RoundedCornerShape(22.dp),
        color = VoidemSuccess.copy(alpha = if (isDarkTheme) 0.12f else 0.08f),
        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = if (isPersian) "اجماع نهایی" else "Final Consensus",
                        tint = VoidemSuccess,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isPersian) "قطعنامه اجماع نهایی" else "Final Consensus Verdict",
                        color = VoidemPrimaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSuccess.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = "${session.consensusScorePercent}%",
                        color = VoidemSuccess,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = MonoFontFamily,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = session.finalVerdict,
                color = VoidemPrimaryText,
                fontSize = 13.5.sp,
                lineHeight = 22.sp,
                fontFamily = AppFontFamily
            )

            if (session.actionableNextSteps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isPersian) "گام‌های اجرایی پیشنهادی" else "Actionable Next Steps",
                        color = VoidemSuccess,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    session.actionableNextSteps.forEachIndexed { idx, step ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = VoidemSuccess,
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = "${idx + 1}. $step",
                                color = VoidemPrimaryText,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }

            if (session.dissentNotes.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemWarning.copy(alpha = 0.10f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isPersian) "نکات احتیاطی و دیدگاه‌های اقلیت" else "Dissent & Watchouts",
                            color = VoidemWarning,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        session.dissentNotes.forEach { note ->
                            Text(
                                text = "• $note",
                                color = VoidemSecondaryText,
                                fontSize = 12.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("roundtable_copy_verdict_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoidemBorderSubtle),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = VoidemPrimaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isPersian) "کپی" else "Copy",
                        color = VoidemPrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily
                    )
                }

                Button(
                    onClick = onSaveToVault,
                    modifier = Modifier
                        .weight(1.1f)
                        .heightIn(min = 48.dp)
                        .testTag("roundtable_save_vault_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.LibraryBooks,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isPersian) "ذخیره خزانه" else "Vault",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1
                    )
                }

                if (session.actionableNextSteps.isNotEmpty()) {
                    Button(
                        onClick = onCreateTasks,
                        modifier = Modifier
                            .weight(1.1f)
                            .heightIn(min = 48.dp)
                            .testTag("roundtable_create_tasks_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemSuccess,
                            contentColor = VoidemOnAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddTask,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isPersian) "ثبت تسک" else "Tasks",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundtableHistoryStripCard(
    history: List<RoundtableSavedSessionRecord>,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onLoadSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("roundtable_history_card"),
        shape = RoundedCornerShape(22.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isPersian) "میزگردهای اخیر (${history.size})" else "Recent Roundtables (${history.size})",
                        color = VoidemPrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
                Text(
                    text = if (isPersian) "لمس برای بازبینی" else "Tap to inspect",
                    color = VoidemMutedText,
                    fontSize = 11.sp,
                    fontFamily = AppFontFamily
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(history, key = { it.id }) { record ->
                    Surface(
                        modifier = Modifier
                            .width(248.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onLoadSession(record.id) }
                            .testTag("roundtable_history_item_${record.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = VoidemSurfaceElevated,
                        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = VoidemSuccess.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${record.consensusScorePercent}%",
                                        color = VoidemSuccess,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = record.savedAt,
                                    color = VoidemMutedText,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily
                                )
                                IconButton(
                                    onClick = { onDeleteSession(record.id) },
                                    modifier = Modifier.testTag("roundtable_history_delete_${record.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = if (isPersian) "حذف جلسه از تاریخچه" else "Delete saved roundtable",
                                        tint = VoidemMutedText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = record.topic.ifBlank { if (isPersian) "جلسه بدون عنوان" else "Untitled Session" },
                                color = VoidemPrimaryText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (record.finalVerdict.isNotBlank()) {
                                Text(
                                    text = record.finalVerdict,
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

