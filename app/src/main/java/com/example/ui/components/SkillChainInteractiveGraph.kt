package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.skills.LiveNodeStatus
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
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
 * Unified UI node model rendered inside [SkillChainInteractiveGraph] for both
 * conditional skill chains and single-skill step sequences.
 */
data class SkillGraphNodeItem(
    val id: String,
    val orderIndex: Int,
    val title: String,
    val subtitle: String,
    val badge: String,
    val edgeLabel: String,
    val targetSummary: String,
    val accentColor: Color,
    val status: LiveNodeStatus,
    val branchLaneOffsetFraction: Float = 0f,
    val isFallbackEdge: Boolean = false,
    val canCycleEdgeCondition: Boolean = false
)

private fun graphNodeStatusColor(status: LiveNodeStatus): Color = when (status) {
    LiveNodeStatus.PENDING -> VoidemSecondaryText
    LiveNodeStatus.RUNNING -> VoidemWarning
    LiveNodeStatus.SUCCEEDED -> VoidemSuccess
    LiveNodeStatus.SKIPPED -> VoidemMutedText
    LiveNodeStatus.FAILED -> VoidemDanger
}

private fun cubicPoint(t: Float, p0: Offset, p1: Offset, p2: Offset, p3: Offset): Offset {
    val u = 1f - t
    val tt = t * t
    val uu = u * u
    val uuu = uu * u
    val ttt = tt * t
    return Offset(
        x = uuu * p0.x + 3f * uu * t * p1.x + 3f * u * tt * p2.x + ttt * p3.x,
        y = uuu * p0.y + 3f * uu * t * p1.y + 3f * u * tt * p2.y + ttt * p3.y
    )
}

/**
 * Interactive Jetpack Compose visual flowchart graph representing a skill chain or step sequence
 * as connected nodes and directional Bezier edges, with live drag-and-drop reordering,
 * deterministic move controls, edge condition cycling, and an expandable node inspector.
 */
@Composable
fun SkillChainInteractiveGraph(
    nodes: List<SkillGraphNodeItem>,
    isPersian: Boolean,
    primaryAccent: Color,
    onMoveNode: (fromIndex: Int, toIndex: Int) -> Unit,
    onCycleEdgeCondition: ((nodeId: String) -> Unit)? = null,
    onRunFromOrTriggerNode: ((node: SkillGraphNodeItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var selectedNodeId by remember(nodes.map { it.id }) {
        mutableStateOf(nodes.firstOrNull()?.id)
    }
    var draggingNodeId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val slotRects = remember { mutableStateMapOf<String, Rect>() }

    val latestNodes by rememberUpdatedState(nodes)
    val latestOnMove by rememberUpdatedState(onMoveNode)

    val hasConnectableEdges = nodes.size >= 2
    val pulseProgress = if (hasConnectableEdges) {
        val pulseTransition = rememberInfiniteTransition(label = "skill_graph_edge_pulse")
        pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "edge_pulse_t"
        ).value
    } else {
        0f
    }

    fun evaluateDragSwap(draggedId: String) {
        val currentList = latestNodes
        val currentIdx = currentList.indexOfFirst { it.id == draggedId }
        if (currentIdx == -1) return
        val draggedBaseRect = slotRects[draggedId] ?: return
        val visualCenterY = draggedBaseRect.center.y + dragOffsetY

        // Check downward swap
        if (dragOffsetY > 0f && currentIdx < currentList.lastIndex) {
            val nextId = currentList[currentIdx + 1].id
            val nextRect = slotRects[nextId]
            if (nextRect != null && visualCenterY > nextRect.center.y) {
                val delta = nextRect.center.y - draggedBaseRect.center.y
                latestOnMove(currentIdx, currentIdx + 1)
                dragOffsetY -= delta
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                return
            }
        }

        // Check upward swap
        if (dragOffsetY < 0f && currentIdx > 0) {
            val prevId = currentList[currentIdx - 1].id
            val prevRect = slotRects[prevId]
            if (prevRect != null && visualCenterY < prevRect.center.y) {
                val delta = draggedBaseRect.center.y - prevRect.center.y
                latestOnMove(currentIdx, currentIdx - 1)
                dragOffsetY += delta
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    if (nodes.isEmpty()) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("skill_chain_interactive_graph_empty"),
            shape = RoundedCornerShape(14.dp),
            color = VoidemBackground,
            border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = if (isPersian) "گراف خالی" else "Empty graph",
                    tint = VoidemSecondaryText,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = if (isPersian) "هنوز گره‌ای برای نمایش در گراف وجود ندارد." else "No skill nodes staged in graph yet.",
                    color = VoidemSecondaryText,
                    fontSize = 12.sp,
                    fontFamily = AppFontFamily
                )
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("skill_chain_interactive_graph"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hint banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(VoidemBackground.copy(alpha = 0.72f))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.DragIndicator,
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isPersian) {
                        "دستگیره را بکشید تا ترتیب گره‌ها تغییر کند • روی یال شرطی بزنید"
                    } else {
                        "Drag handle or long-press node to reorder • Tap edge badge to cycle condition"
                    },
                    color = VoidemSecondaryText,
                    fontSize = 10.sp,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            VoidemBadge(
                text = "${nodes.size} ${if (isPersian) "گره" else "NODES"}",
                color = primaryAccent
            )
        }

        // Interactive Graph Board (Canvas + Draggable Node Cards + Tappable Edge Pills)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = VoidemBackground,
            border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .onGloballyPositioned { coords -> containerCoords = coords }
            ) {
                // Background Grid & Live Bezier Edges Canvas
                Canvas(modifier = Modifier.matchParentSize()) {
                    // Subtle technical graph dot matrix
                    val gridStep = with(density) { 20.dp.toPx() }
                    var gx = gridStep * 0.5f
                    while (gx < size.width) {
                        var gy = gridStep * 0.5f
                        while (gy < size.height) {
                            drawCircle(
                                color = VoidemBorderSubtle.copy(alpha = 0.55f),
                                radius = 1.2f,
                                center = Offset(gx, gy)
                            )
                            gy += gridStep
                        }
                        gx += gridStep
                    }

                    // Directional Bezier Edges between consecutive nodes
                    for (i in 0 until nodes.lastIndex) {
                        val fromNode = nodes[i]
                        val toNode = nodes[i + 1]
                        val fromBase = slotRects[fromNode.id] ?: continue
                        val toBase = slotRects[toNode.id] ?: continue

                        val fromShiftY = if (draggingNodeId == fromNode.id) dragOffsetY else 0f
                        val toShiftY = if (draggingNodeId == toNode.id) dragOffsetY else 0f

                        val startPort = Offset(
                            x = fromBase.center.x,
                            y = fromBase.bottom + fromShiftY
                        )
                        val endPort = Offset(
                            x = toBase.center.x,
                            y = toBase.top + toShiftY
                        )
                        val spanY = (endPort.y - startPort.y).coerceAtLeast(24f)
                        val laneCurveBoost = if (toNode.branchLaneOffsetFraction > 0f) 46f else 18f
                        val cp1 = Offset(startPort.x - laneCurveBoost * 0.35f, startPort.y + spanY * 0.48f)
                        val cp2 = Offset(endPort.x + laneCurveBoost * 0.55f, endPort.y - spanY * 0.48f)

                        val edgeColor = when {
                            fromNode.status == LiveNodeStatus.FAILED && toNode.isFallbackEdge -> VoidemWarning
                            fromNode.status == LiveNodeStatus.SUCCEEDED -> VoidemSuccess
                            fromNode.status == LiveNodeStatus.RUNNING -> VoidemWarning
                            toNode.isFallbackEdge -> VoidemDanger
                            else -> primaryAccent
                        }

                        val path = Path().apply {
                            moveTo(startPort.x, startPort.y)
                            cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, endPort.x, endPort.y - 4f)
                        }

                        drawPath(
                            path = path,
                            color = edgeColor.copy(alpha = 0.85f),
                            style = Stroke(
                                width = 4.5f,
                                cap = StrokeCap.Round,
                                pathEffect = if (toNode.isFallbackEdge) {
                                    PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                                } else {
                                    null
                                }
                            )
                        )

                        // Travelling signal pulse along active/normal paths
                        val pulseOffset = cubicPoint(pulseProgress, startPort, cp1, cp2, endPort)
                        drawCircle(
                            color = edgeColor.copy(alpha = 0.35f),
                            radius = 9f,
                            center = pulseOffset
                        )
                        drawCircle(
                            color = edgeColor,
                            radius = 4.5f,
                            center = pulseOffset
                        )

                        // Output & Input Port Nodes
                        drawCircle(
                            color = edgeColor,
                            radius = 5.5f,
                            center = startPort
                        )
                        drawCircle(
                            color = VoidemBackground,
                            radius = 2.5f,
                            center = startPort
                        )

                        // Arrow head pointing into target input port
                        drawLine(
                            color = edgeColor,
                            start = Offset(endPort.x - 8f, endPort.y - 10f),
                            end = Offset(endPort.x, endPort.y - 2f),
                            strokeWidth = 4.5f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = edgeColor,
                            start = Offset(endPort.x + 8f, endPort.y - 10f),
                            end = Offset(endPort.x, endPort.y - 2f),
                            strokeWidth = 4.5f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Foreground Nodes & Interactive Edge Pills
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    nodes.forEachIndexed { idx, node ->
                        androidx.compose.runtime.key(node.id) {
                        val isDragging = draggingNodeId == node.id
                        val isSelected = selectedNodeId == node.id
                        val statusColor = graphNodeStatusColor(node.status)
                        val animatedBorderColor by animateColorAsState(
                            targetValue = when {
                                isDragging -> VoidemNeonCyan
                                isSelected -> node.accentColor
                                else -> statusColor.copy(alpha = 0.68f)
                            },
                            label = "node_border_color"
                        )
                        val animatedScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.03f else 1f,
                            animationSpec = spring(stiffness = 500f),
                            label = "node_drag_scale"
                        )
                        val animatedElevation by animateDpAsState(
                            targetValue = if (isDragging) 14.dp else if (isSelected) 4.dp else 0.dp,
                            label = "node_drag_elevation"
                        )
                        val indentStart = (node.branchLaneOffsetFraction * 18f).dp

                        // Outer layout wrapper records unshifted resting slot bounds cleanly
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = indentStart)
                                .zIndex(if (isDragging) 10f else 1f)
                                .onGloballyPositioned { coords ->
                                    val parent = containerCoords ?: return@onGloballyPositioned
                                    if (parent.isAttached && coords.isAttached) {
                                        val topLeft = parent.localPositionOf(coords, Offset.Zero)
                                        slotRects[node.id] = Rect(
                                            left = topLeft.x,
                                            top = topLeft.y,
                                            right = topLeft.x + coords.size.width,
                                            bottom = topLeft.y + coords.size.height
                                        )
                                    }
                                }
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        translationY = if (isDragging) dragOffsetY else 0f
                                        scaleX = animatedScale
                                        scaleY = animatedScale
                                        shadowElevation = with(density) { animatedElevation.toPx() }
                                    }
                                    .pointerInput(node.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggingNodeId = node.id
                                                dragOffsetY = 0f
                                                selectedNodeId = node.id
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount.y
                                                evaluateDragSwap(node.id)
                                            },
                                            onDragEnd = {
                                                draggingNodeId = null
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingNodeId = null
                                                dragOffsetY = 0f
                                            }
                                        )
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedNodeId = node.id }
                                    .testTag("graph_node_card_$idx"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected || isDragging) VoidemSurfaceElevated else VoidemSurface,
                                border = BorderStroke(if (isSelected || isDragging) 2.dp else 1.25.dp, animatedBorderColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Dedicated immediate drag handle (no long-press required)
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isDragging) VoidemNeonCyan.copy(alpha = 0.24f)
                                                else node.accentColor.copy(alpha = 0.14f)
                                            )
                                            .pointerInput(node.id) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggingNodeId = node.id
                                                        dragOffsetY = 0f
                                                        selectedNodeId = node.id
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragOffsetY += dragAmount.y
                                                        evaluateDragSwap(node.id)
                                                    },
                                                    onDragEnd = {
                                                        draggingNodeId = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggingNodeId = null
                                                        dragOffsetY = 0f
                                                    }
                                                )
                                            }
                                            .testTag("graph_node_drag_handle_$idx"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DragIndicator,
                                                contentDescription = if (isPersian) "کشیدن برای جابجایی گام" else "Drag to reorder step",
                                                tint = if (isDragging) VoidemNeonCyan else node.accentColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "#${idx + 1}",
                                                color = node.accentColor,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = MonoFontFamily
                                            )
                                        }
                                    }

                                    // Node body
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            VoidemBadge(text = node.badge, color = node.accentColor)
                                            VoidemBadge(
                                                text = if (isPersian) node.status.labelFa else node.status.labelEn,
                                                color = statusColor
                                            )
                                        }
                                        Text(
                                            text = node.title,
                                            color = VoidemPrimaryText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = node.subtitle,
                                            color = VoidemSecondaryText,
                                            fontSize = 10.sp,
                                            fontFamily = MonoFontFamily,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Accessibility / precision Move Up & Down controls
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    selectedNodeId = node.id
                                                    onMoveNode(idx, idx - 1)
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(48.dp)
                                                .testTag("graph_node_move_up_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowUp,
                                                contentDescription = if (isPersian) "انتقال به بالا" else "Move node up",
                                                tint = if (idx > 0) VoidemPrimaryText else VoidemMutedText.copy(alpha = 0.35f)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < nodes.lastIndex) {
                                                    selectedNodeId = node.id
                                                    onMoveNode(idx, idx + 1)
                                                }
                                            },
                                            enabled = idx < nodes.lastIndex,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(48.dp)
                                                .testTag("graph_node_move_down_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = if (isPersian) "انتقال به پایین" else "Move node down",
                                                tint = if (idx < nodes.lastIndex) VoidemPrimaryText else VoidemMutedText.copy(alpha = 0.35f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Edge badge row positioned along the Bezier connector curve
                        if (idx < nodes.lastIndex) {
                            val nextNode = nodes[idx + 1]
                            val edgeAccent = if (nextNode.isFallbackEdge) VoidemDanger else primaryAccent
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .then(
                                            if (nextNode.canCycleEdgeCondition && onCycleEdgeCondition != null) {
                                                Modifier
                                                    .clickable { onCycleEdgeCondition(nextNode.id) }
                                                    .testTag("graph_edge_cycle_${idx + 1}")
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    shape = RoundedCornerShape(10.dp),
                                    color = VoidemSurfaceElevated.copy(alpha = 0.94f),
                                    border = BorderStroke(1.dp, edgeAccent.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(edgeAccent)
                                        )
                                        Text(
                                            text = nextNode.edgeLabel,
                                            color = edgeAccent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily
                                        )
                                        if (nextNode.canCycleEdgeCondition && onCycleEdgeCondition != null) {
                                            Icon(
                                                imageVector = Icons.Default.SwapHoriz,
                                                contentDescription = if (isPersian) "تغییر شرط اتصال" else "Cycle branch condition",
                                                tint = edgeAccent,
                                                modifier = Modifier.size(13.dp)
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
        }

        // Selected Node Detail Inspector
        val selectedNode = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.firstOrNull()
        AnimatedVisibility(visible = selectedNode != null) {
            selectedNode?.let { sel ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("graph_selected_node_inspector"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated,
                    border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, sel.accentColor.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VoidemBadge(
                                    text = if (isPersian) "جزئیات گام #${sel.orderIndex}" else "INSPECTOR #${sel.orderIndex}",
                                    color = sel.accentColor
                                )
                                VoidemBadge(
                                    text = if (isPersian) sel.status.labelFa else sel.status.labelEn,
                                    color = graphNodeStatusColor(sel.status)
                                )
                            }
                            if (sel.canCycleEdgeCondition && onCycleEdgeCondition != null) {
                                OutlinedButton(
                                    onClick = { onCycleEdgeCondition(sel.id) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    border = BorderStroke(0.5.dp, VoidemWarning.copy(alpha = 0.55f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapHoriz,
                                        contentDescription = if (isPersian) "تغییر شرط گره" else "Cycle condition",
                                        tint = VoidemWarning,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isPersian) "تغییر شرط" else "Condition",
                                        color = VoidemWarning,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }

                        Text(
                            text = sel.title,
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = sel.targetSummary,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = MonoFontFamily
                        )

                        if (onRunFromOrTriggerNode != null) {
                            OutlinedButton(
                                onClick = { onRunFromOrTriggerNode(sel) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = VoidemNeonCyan),
                                border = BorderStroke(0.5.dp, VoidemNeonCyan.copy(alpha = 0.5f))
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = if (isPersian) "اجرای مستقیم گره" else "Run highlighted node",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "اجرای مستقیم این گره" else "Run Highlighted Node",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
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
