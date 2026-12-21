package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.RoundtableAgentSeat
import com.example.models.RoundtableAgentTurnStatus
import com.example.models.RoundtableAgreementDelta
import com.example.models.RoundtablePhaseState
import com.example.models.RoundtablePhaseStatus
import com.example.models.RoundtableRunState
import com.example.models.RoundtableSessionState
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun roundtableSeatAccent(accentIndex: Int): Color = when (accentIndex % 6) {
    0 -> VoidemPrimaryAccent
    1 -> VoidemDanger
    2 -> VoidemSuccess
    3 -> VoidemWarning
    4 -> VoidemSecondaryAccent
    else -> VoidemNeonCyan
}

fun roundtablePhaseStatusColor(status: RoundtablePhaseStatus): Color = when (status) {
    RoundtablePhaseStatus.PENDING -> VoidemMutedText
    RoundtablePhaseStatus.IN_PROGRESS -> VoidemPrimaryAccent
    RoundtablePhaseStatus.PAUSED -> VoidemWarning
    RoundtablePhaseStatus.COMPLETED -> VoidemSuccess
    RoundtablePhaseStatus.ERROR -> VoidemDanger
}

@Composable
fun RoundtableCircularDiagramCard(
    session: RoundtableSessionState,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onSelectAgent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val seatedAgents = session.enabledAgents
    val inspectedPhase = session.inspectedPhase
    val animatedOverallProgress by animateFloatAsState(
        targetValue = session.overallProgress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "roundtable_overall_progress"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "roundtable_live_motion")
    val signalPulseT by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc_pulse_t"
    )
    val speakingGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speaker_glow_alpha"
    )

    val primaryAccent = VoidemPrimaryAccent
    val secondaryAccent = VoidemSecondaryAccent
    val tertiaryAccent = VoidemNeonCyan
    val successColor = VoidemSuccess
    val warningColor = VoidemWarning
    val dangerColor = VoidemDanger
    val borderSubtle = VoidemBorderSubtle
    val surfaceElevated = VoidemSurfaceElevated

    val orbRingColor by animateColorAsState(
        targetValue = when (session.runState) {
            RoundtableRunState.RUNNING -> primaryAccent
            RoundtableRunState.PAUSED -> warningColor
            RoundtableRunState.COMPLETED -> successColor
            RoundtableRunState.ERROR -> dangerColor
            RoundtableRunState.IDLE -> borderSubtle
        },
        animationSpec = tween(250),
        label = "orb_ring_color"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("roundtable_circular_diagram"),
        shape = RoundedCornerShape(24.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Diagram Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) "میزگرد زنده عامل‌های هوش مصنوعی" else "Live AI Agent Roundtable",
                        color = VoidemPrimaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) {
                            "برای فیلتر و بررسی دیدگاه هر عامل روی صندلی آن ضربه بزنید"
                        } else {
                            "Tap any seated agent to filter and inspect their arguments"
                        },
                        color = VoidemSecondaryText,
                        fontSize = 11.5.sp,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = orbRingColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (isPersian) session.runState.labelFa else session.runState.labelEn,
                        color = if (session.runState == RoundtableRunState.IDLE) VoidemSecondaryText else orbRingColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Responsive Polar Canvas + Accessible 48dp Agent Seats
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(296.dp),
                contentAlignment = Alignment.Center
            ) {
                val minSideDp = min(maxWidth.value, maxHeight.value)
                val orbitRadiusDp = (minSideDp * 0.36f).coerceIn(82f, 118f)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val orbitRadiusPx = orbitRadiusDp.dp.toPx()
                    val orbRadiusPx = (orbitRadiusPx * 0.44f).coerceIn(36.dp.toPx(), 52.dp.toPx())

                    // Subtle atmospheric radial gradient behind roundtable
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                orbRingColor.copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = orbitRadiusPx * 1.28f
                        ),
                        radius = orbitRadiusPx * 1.28f,
                        center = center
                    )

                    // Outer dashed orbital guide track
                    drawCircle(
                        color = borderSubtle.copy(alpha = if (isDarkTheme) 0.75f else 0.9f),
                        radius = orbitRadiusPx,
                        center = center,
                        style = Stroke(
                            width = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    )

                    // Inner table rim
                    drawCircle(
                        color = surfaceElevated.copy(alpha = 0.85f),
                        radius = orbRadiusPx + 10.dp.toPx(),
                        center = center
                    )

                    // Precompute polar seat positions in canvas coordinates
                    val seatOffsets = mutableMapOf<String, Offset>()
                    val totalSeats = seatedAgents.size.coerceAtLeast(1)
                    seatedAgents.forEachIndexed { idx, seat ->
                        val angleRad = (-PI / 2.0) + (2.0 * PI * idx / totalSeats)
                        val sx = center.x + (orbitRadiusPx * cos(angleRad)).toFloat()
                        val sy = center.y + (orbitRadiusPx * sin(angleRad)).toFloat()
                        seatOffsets[seat.id] = Offset(sx, sy)
                    }

                    // Draw subtle spokes from each seated agent to the table center
                    seatedAgents.forEach { seat ->
                        val seatPos = seatOffsets[seat.id] ?: return@forEach
                        val isActiveSpoke = seat.id == session.activeSpeakerAgentId || seat.id == session.selectedAgentId
                        val spokeColor = when {
                            seat.id == session.activeSpeakerAgentId -> primaryAccent.copy(alpha = 0.75f)
                            seat.id == session.selectedAgentId -> tertiaryAccent.copy(alpha = 0.65f)
                            seat.turnStatus == RoundtableAgentTurnStatus.SPOKE -> successColor.copy(alpha = 0.25f)
                            else -> borderSubtle.copy(alpha = 0.35f)
                        }
                        drawLine(
                            color = spokeColor,
                            start = seatPos,
                            end = center,
                            strokeWidth = if (isActiveSpoke) 2.2.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        if (seat.turnStatus == RoundtableAgentTurnStatus.THINKING) {
                            // Animated pulse traveling from speaking agent to central consensus orb
                            val pulsePos = Offset(
                                x = seatPos.x + (center.x - seatPos.x) * signalPulseT,
                                y = seatPos.y + (center.y - seatPos.y) * signalPulseT
                            )
                            drawCircle(
                                color = primaryAccent.copy(alpha = speakingGlowAlpha),
                                radius = 5.dp.toPx(),
                                center = pulsePos
                            )
                        }
                    }

                    // Draw directional peer-to-peer critique / resolution Bezier arcs
                    inspectedPhase.contributions.forEach { contrib ->
                        val from = seatOffsets[contrib.agentId] ?: return@forEach
                        val targetId = contrib.targetAgentId ?: return@forEach
                        val to = seatOffsets[targetId] ?: return@forEach
                        val isFocusedArc = session.selectedAgentId == null ||
                            session.selectedAgentId == contrib.agentId ||
                            session.selectedAgentId == targetId
                        val arcColor = when (contrib.agreementDelta) {
                            RoundtableAgreementDelta.CHALLENGE -> secondaryAccent
                            RoundtableAgreementDelta.SYNTHESIZE -> tertiaryAccent
                            RoundtableAgreementDelta.ALIGN -> successColor
                            RoundtableAgreementDelta.NEUTRAL -> primaryAccent
                        }.copy(alpha = if (isFocusedArc) 0.72f else 0.16f)

                        // Quadratic curve pulled slightly toward the table center
                        val control = Offset(
                            x = (from.x + to.x) * 0.5f * 0.58f + center.x * 0.42f,
                            y = (from.y + to.y) * 0.5f * 0.58f + center.y * 0.42f
                        )
                        val curvePath = Path().apply {
                            moveTo(from.x, from.y)
                            quadraticTo(control.x, control.y, to.x, to.y)
                        }
                        drawPath(
                            path = curvePath,
                            color = arcColor,
                            style = Stroke(
                                width = if (isFocusedArc) 2.dp.toPx() else 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        )
                        if (isFocusedArc) {
                            // Evaluate quadratic Bezier point at signalPulseT for traveling pulse dot
                            val t = signalPulseT
                            val inv = 1f - t
                            val px = inv * inv * from.x + 2f * inv * t * control.x + t * t * to.x
                            val py = inv * inv * from.y + 2f * inv * t * control.y + t * t * to.y
                            drawCircle(
                                color = arcColor.copy(alpha = 0.95f),
                                radius = 3.5.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }
                    }

                    // Central Progress Arc around the Consensus Orb
                    val arcInset = orbRadiusPx + 5.dp.toPx()
                    val arcTopLeft = Offset(center.x - arcInset, center.y - arcInset)
                    val arcSize = Size(arcInset * 2f, arcInset * 2f)
                    drawArc(
                        color = borderSubtle.copy(alpha = 0.5f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    if (animatedOverallProgress > 0.005f) {
                        drawArc(
                            color = orbRingColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedOverallProgress,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Center Consensus Orb Label
                Surface(
                    shape = CircleShape,
                    color = VoidemSurface,
                    border = BorderStroke(1.dp, orbRingColor.copy(alpha = 0.4f)),
                    modifier = Modifier.size(92.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = inspectedPhase.phase.code,
                            color = orbRingColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                        val displayPercent = if (session.consensusScorePercent > 0) {
                            session.consensusScorePercent
                        } else {
                            (animatedOverallProgress * 100f).toInt()
                        }
                        Text(
                            text = "$displayPercent%",
                            color = VoidemPrimaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = MonoFontFamily
                        )
                        Text(
                            text = if (session.consensusScorePercent > 0) {
                                if (isPersian) "اجماع" else "Consensus"
                            } else {
                                if (isPersian) "پیشرفت" else "Progress"
                            },
                            color = VoidemMutedText,
                            fontSize = 10.sp,
                            fontFamily = AppFontFamily,
                            maxLines = 1
                        )
                    }
                }

                // Polar-Positioned Accessible 48dp Interactive Agent Seats
                val seatCount = seatedAgents.size.coerceAtLeast(1)
                seatedAgents.forEachIndexed { idx, seat ->
                    val angleRad = (-PI / 2.0) + (2.0 * PI * idx / seatCount)
                    val offsetX = (orbitRadiusDp * cos(angleRad)).dp
                    val offsetY = (orbitRadiusDp * sin(angleRad)).dp
                    val isSelected = session.selectedAgentId == seat.id
                    val isThinking = seat.turnStatus == RoundtableAgentTurnStatus.THINKING
                    val seatAccent = roundtableSeatAccent(seat.accentIndex)
                    val ringColor = when {
                        isSelected -> VoidemInfo
                        isThinking -> VoidemPrimaryAccent
                        seat.turnStatus == RoundtableAgentTurnStatus.SPOKE -> VoidemSuccess
                        seat.turnStatus == RoundtableAgentTurnStatus.ERROR -> VoidemDanger
                        else -> seatAccent.copy(alpha = 0.55f)
                    }
                    val seatLabel = if (isPersian) seat.nameFa else seat.nameEn

                    Box(
                        modifier = Modifier
                            .offset(x = offsetX, y = offsetY)
                            .sizeIn(minWidth = 56.dp, minHeight = 56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isThinking) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(VoidemPrimaryAccent.copy(alpha = speakingGlowAlpha * 0.45f))
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectAgent(seat.id)
                                }
                                .semantics {
                                    contentDescription = if (isPersian) {
                                        "عامل $seatLabel، وضعیت ${seat.turnStatus.labelFa}"
                                    } else {
                                        "$seatLabel agent, status ${seat.turnStatus.labelEn}"
                                    }
                                }
                                .testTag("roundtable_seat_${seat.id}")
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) ringColor.copy(alpha = 0.24f) else VoidemSurfaceElevated,
                                border = BorderStroke(if (isSelected || isThinking) 2.2.dp else 1.4.dp, ringColor),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = seat.initials,
                                        color = if (isSelected || isThinking) ringColor else VoidemPrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = VoidemSurface.copy(alpha = 0.92f)
                            ) {
                                Text(
                                    text = seatLabel,
                                    color = if (isSelected) ringColor else VoidemPrimaryText,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendPill(VoidemPrimaryAccent, if (isPersian) "در حال بیان" else "Speaking")
                LegendPill(VoidemSecondaryAccent, if (isPersian) "نقد متقابل" else "Critique")
                LegendPill(VoidemNeonCyan, if (isPersian) "حل اختلاف" else "Resolution")
                LegendPill(VoidemSuccess, if (isPersian) "تاییدشده" else "Done")
            }
        }
    }
}

@Composable
private fun LegendPill(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = VoidemSecondaryText,
            fontSize = 10.5.sp,
            fontFamily = AppFontFamily,
            maxLines = 1
        )
    }
}

@Composable
fun RoundtableFourPhaseStepperCard(
    phases: List<RoundtablePhaseState>,
    selectedPhaseIndex: Int,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onSelectPhase: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("roundtable_four_phase_stepper"),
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
                Text(
                    text = if (isPersian) "پیشرفت ۴ مرحله هم‌اندیشی" else "4-Phase Deliberation Progress",
                    color = VoidemPrimaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
                val completedCount = phases.count { it.status == RoundtablePhaseStatus.COMPLETED }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VoidemSurfaceElevated
                ) {
                    Text(
                        text = "$completedCount / ${phases.size}",
                        color = if (completedCount == phases.size) VoidemSuccess else VoidemSecondaryText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            phases.forEachIndexed { index, phaseState ->
                val isSelected = index == selectedPhaseIndex
                val statusColor = roundtablePhaseStatusColor(phaseState.status)
                val animatedProgress by animateFloatAsState(
                    targetValue = phaseState.progress.coerceIn(0f, 1f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "phase_progress_$index"
                )
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        statusColor.copy(alpha = if (isDarkTheme) 0.14f else 0.10f)
                    } else {
                        VoidemSurfaceElevated.copy(alpha = if (isDarkTheme) 0.65f else 0.55f)
                    },
                    animationSpec = tween(180),
                    label = "phase_bg_$index"
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPhase(index)
                        }
                        .testTag("roundtable_phase_step_$index"),
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor,
                    border = if (isSelected) BorderStroke(1.2.dp, statusColor.copy(alpha = 0.65f)) else null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Phase Number / Status Badge
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                when (phaseState.status) {
                                    RoundtablePhaseStatus.COMPLETED -> Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = if (isPersian) "تکمیل‌شده" else "Completed",
                                        tint = VoidemSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    RoundtablePhaseStatus.ERROR -> Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = if (isPersian) "خطا" else "Error",
                                        tint = VoidemDanger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    else -> Text(
                                        text = "${phaseState.phase.phaseNumber}",
                                        color = statusColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) phaseState.phase.titleFa else phaseState.phase.titleEn,
                                    color = VoidemPrimaryText,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isPersian) phaseState.phase.subtitleFa else phaseState.phase.subtitleEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusColor.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = if (isPersian) phaseState.status.labelFa else phaseState.status.labelEn,
                                        color = statusColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = AppFontFamily,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                val pct = (animatedProgress * 100f).toInt()
                                val timeSuffix = if (phaseState.durationMs > 0L) {
                                    " • ${phaseState.durationMs}ms"
                                } else ""
                                Text(
                                    text = "$pct%$timeSuffix",
                                    color = VoidemMutedText,
                                    fontSize = 10.5.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }

                        // Sleek Animated Phase Progress Track
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(VoidemBorderSubtle.copy(alpha = 0.5f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoundtableControlDock(
    session: RoundtableSessionState,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onStartOrPause: () -> Unit,
    onStepNext: () -> Unit,
    onRetry: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isRunning = session.runState == RoundtableRunState.RUNNING
    val isPaused = session.runState == RoundtableRunState.PAUSED
    val isCompleted = session.runState == RoundtableRunState.COMPLETED
    val hasTopic = session.topic.isNotBlank()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = VoidemSurface,
            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Primary Start / Pause / Resume / Restart button
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStartOrPause()
                    },
                    enabled = isRunning || hasTopic,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("roundtable_start_pause_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) VoidemWarning else VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isRunning -> Icons.Default.Pause
                            isCompleted -> Icons.Default.Refresh
                            else -> Icons.Default.PlayArrow
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isRunning -> if (isPersian) "توقف" else "Pause"
                            isPaused -> if (isPersian) "ادامه اجرا" else "Resume"
                            isCompleted -> if (isPersian) "اجرای مجدد" else "Run Again"
                            else -> if (isPersian) "شروع میزگرد" else "Start"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Step Next Phase Button
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStepNext()
                    },
                    enabled = !isRunning && hasTopic,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("roundtable_step_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VoidemBorderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = if (isPersian) "مرحله بعد" else "Step next phase",
                        tint = if (!isRunning && hasTopic) VoidemPrimaryAccent else VoidemMutedText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPersian) "گام بعدی" else "Step",
                        color = if (!isRunning && hasTopic) VoidemPrimaryText else VoidemMutedText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily,
                        maxLines = 1
                    )
                }

                // Reset Session Button
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReset()
                        }
                        .testTag("roundtable_reset_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = if (isPersian) "بازنشانی جلسه" else "Reset session",
                            tint = VoidemSecondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Transparent Error Recovery Banner with Retry Action
        val errMsg = session.errorMessage
        if (session.runState == RoundtableRunState.ERROR && !errMsg.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("roundtable_error_banner"),
                shape = RoundedCornerShape(16.dp),
                color = VoidemDanger.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = if (isPersian) "خطا" else "Error",
                        tint = VoidemDanger,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = errMsg,
                        color = VoidemPrimaryText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("roundtable_retry_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemDanger,
                            contentColor = VoidemOnAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isPersian) "تلاش مجدد" else "Retry",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}
