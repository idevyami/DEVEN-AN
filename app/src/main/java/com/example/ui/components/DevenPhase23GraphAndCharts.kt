package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AppScreen
import com.example.models.KnowledgeGraphAutoLinkState
import com.example.models.MainUiState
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class ConstellationNode(
    val id: String,
    val label: String,
    val subtitle: String,
    val category: String, // "SUBSYSTEM", "OBSIDIAN", "MCP"
    val normX: Float,     // 0.1f..0.9f
    val normY: Float,     // 0.1f..0.9f
    val color: Color,
    val targetScreen: AppScreen,
    val sourceNoteId: String? = null
)

data class ConstellationEdge(
    val fromId: String,
    val toId: String,
    val isSemanticWikiEdge: Boolean = false
)

data class TelemetryHistorySample(
    val label: String,
    val batteryPercent: Int,
    val memoryUsedMb: Int,
    val sqliteIndexedRows: Int,
    val avgAppLatencyMs: Int
)

object KnowledgeGraphLayoutBuilder {
    fun buildGraph(state: MainUiState): Pair<List<ConstellationNode>, List<ConstellationEdge>> {
        val nodes = mutableListOf<ConstellationNode>()
        val edges = mutableListOf<ConstellationEdge>()

        // Central Steroids / Omni-Sync Core
        val coreId = "core_omni"
        nodes.add(
            ConstellationNode(
                id = coreId,
                label = "OMNI CORE 10/10",
                subtitle = "Steroids AI + Unified Sync Bus",
                category = "SUBSYSTEM",
                normX = 0.50f,
                normY = 0.50f,
                color = VoidemPrimaryAccent,
                targetScreen = AppScreen.MOBILE_AI_ON_STEROIDS
            )
        )

        // Inner ring: Key Subsystems
        val subsystemSpecs = listOf(
            Triple("sub_council", "9-App Council", AppScreen.AI_COUNCIL),
            Triple("sub_forge", "Prompt Forge", AppScreen.PROMPT_MCP_STUDIO),
            Triple("sub_vault", "Obsidian Vault", AppScreen.OBSIDIAN_NOTEBOOK_VAULT),
            Triple("sub_projects", "CPM Projects", AppScreen.PROJECTS),
            Triple("sub_workflow", "Workflow DAG", AppScreen.WORKFLOWS),
            Triple("sub_memory", "3-Tier Memory", AppScreen.MEMORY)
        )
        subsystemSpecs.forEachIndexed { idx, (id, title, screen) ->
            val angle = (2.0 * PI * idx / subsystemSpecs.size) - PI / 2.0
            val nx = (0.50 + 0.24 * cos(angle)).toFloat()
            val ny = (0.50 + 0.25 * sin(angle)).toFloat()
            nodes.add(
                ConstellationNode(
                    id = id,
                    label = title,
                    subtitle = "Core DEVEN Subsystem",
                    category = "SUBSYSTEM",
                    normX = nx,
                    normY = ny,
                    color = if (idx % 2 == 0) VoidemSecondaryAccent else VoidemSuccess,
                    targetScreen = screen
                )
            )
            edges.add(ConstellationEdge(coreId, id))
        }

        // Outer ring: Live Obsidian Notes & real semantic [[WikiLinks]]
        val topNotes = state.obsidianNotes.take(12)
        val noteNodeIdByLowerTitle = mutableMapOf<String, String>()
        topNotes.forEachIndexed { idx, note ->
            val angle = (2.0 * PI * idx / topNotes.size.coerceAtLeast(1)) + 0.35
            val nx = (0.50 + 0.41 * cos(angle)).toFloat().coerceIn(0.08f, 0.92f)
            val ny = (0.50 + 0.40 * sin(angle)).toFloat().coerceIn(0.10f, 0.90f)
            val noteNodeId = "note_${note.id}"
            noteNodeIdByLowerTitle[note.title.trim().lowercase()] = noteNodeId
            nodes.add(
                ConstellationNode(
                    id = noteNodeId,
                    label = note.title.take(18),
                    subtitle = "${note.folder} • ${note.wikiLinks.size} WikiLinks",
                    category = "OBSIDIAN",
                    normX = nx,
                    normY = ny,
                    color = VoidemNeonCyan,
                    targetScreen = AppScreen.OBSIDIAN_NOTEBOOK_VAULT,
                    sourceNoteId = note.id
                )
            )
            edges.add(ConstellationEdge("sub_vault", noteNodeId))
            if (idx % 2 == 0) {
                edges.add(ConstellationEdge(coreId, noteNodeId))
            }
        }

        // Direct semantic note-to-note [[WikiLink]] edges
        val addedSemanticPairs = mutableSetOf<String>()
        topNotes.forEach { src ->
            val fromNodeId = "note_${src.id}"
            src.wikiLinks.forEach { rawLink ->
                val cleanTarget = rawLink.removePrefix("[[").removeSuffix("]]").trim().lowercase()
                val toNodeId = noteNodeIdByLowerTitle[cleanTarget]
                if (toNodeId != null && toNodeId != fromNodeId) {
                    val key = listOf(fromNodeId, toNodeId).sorted().joinToString("::")
                    if (addedSemanticPairs.add(key)) {
                        edges.add(ConstellationEdge(fromNodeId, toNodeId, isSemanticWikiEdge = true))
                    }
                }
            }
        }

        // MCP Tool nodes
        val topMcp = state.steroidsMcpToolCallHistory.take(3)
        topMcp.forEachIndexed { idx, call ->
            val angle = 0.85 + idx * 1.9
            val nx = (0.50 + 0.36 * cos(angle)).toFloat().coerceIn(0.10f, 0.90f)
            val ny = (0.50 + 0.36 * sin(angle)).toFloat().coerceIn(0.10f, 0.90f)
            val mcpNodeId = "mcp_${call.id}"
            nodes.add(
                ConstellationNode(
                    id = mcpNodeId,
                    label = call.toolName.take(16),
                    subtitle = "${call.originAppName} • ${call.executionStatusBadge}",
                    category = "MCP",
                    normX = nx,
                    normY = ny,
                    color = VoidemWarning,
                    targetScreen = AppScreen.MOBILE_AI_ON_STEROIDS
                )
            )
            edges.add(ConstellationEdge(coreId, mcpNodeId))
            edges.add(ConstellationEdge("sub_forge", mcpNodeId))
        }

        return nodes to edges
    }
}

@Composable
fun InteractiveZoomableKnowledgeGraphCard(
    state: MainUiState,
    onNavigateToScreen: (AppScreen) -> Unit,
    modifier: Modifier = Modifier,
    autoLinkState: KnowledgeGraphAutoLinkState? = null,
    onRunAiAutoLink: (() -> Unit)? = null,
    onSelectNoteById: ((String) -> Unit)? = null
) {
    val isFa = state.isPersian
    val notesLinkSignature = remember(state.obsidianNotes) {
        state.obsidianNotes.joinToString("|") { "${it.id}:${it.wikiLinks.size}" }
    }
    val (allNodes, allEdges) = remember(
        notesLinkSignature,
        state.steroidsMcpToolCallHistory.size,
        state.unifiedOmniSyncReport.syncCycleNumber
    ) {
        KnowledgeGraphLayoutBuilder.buildGraph(state)
    }

    var filterCategory by remember { mutableStateOf("ALL") }
    val visibleNodes = remember(allNodes, filterCategory) {
        if (filterCategory == "ALL") allNodes else allNodes.filter { it.category == filterCategory }
    }
    val visibleNodeIds = remember(visibleNodes) { visibleNodes.map { it.id }.toSet() }
    val visibleEdges = remember(allEdges, visibleNodeIds) {
        allEdges.filter { it.fromId in visibleNodeIds && it.toId in visibleNodeIds }
    }
    val semanticEdgesCount = remember(visibleEdges) { visibleEdges.count { it.isSemanticWikiEdge } }

    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedNode by remember(notesLinkSignature) { mutableStateOf<ConstellationNode?>(allNodes.firstOrNull()) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("interactive_knowledge_graph_card"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = if (isFa) "نقشه گراف دانش" else "Interactive Knowledge Graph",
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isFa) "نقشه گراف دانش" else "Interactive Knowledge Graph",
                            color = VoidemPrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isFa) {
                                "${visibleNodes.size} گره • ${visibleEdges.size} پیوند ($semanticEdgesCount معنایی) • ${(scale * 100).toInt()}٪"
                            } else {
                                "${visibleNodes.size} Nodes • ${visibleEdges.size} Links ($semanticEdgesCount Wiki) • ${(scale * 100).toInt()}%"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { scale = (scale - 0.25f).coerceIn(0.65f, 2.8f) },
                        modifier = Modifier.testTag("graph_zoom_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = if (isFa) "کوچک‌نمایی گراف" else "Zoom out graph",
                            tint = VoidemSecondaryText
                        )
                    }
                    IconButton(
                        onClick = { scale = (scale + 0.25f).coerceIn(0.65f, 2.8f) },
                        modifier = Modifier.testTag("graph_zoom_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = if (isFa) "بزرگ‌نمایی گراف" else "Zoom in graph",
                            tint = VoidemSecondaryText
                        )
                    }
                    IconButton(
                        onClick = {
                            scale = 1f
                            panOffset = Offset.Zero
                        },
                        modifier = Modifier.testTag("reset_graph_zoom_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = if (isFa) "بازنشانی بزرگ‌نمایی گراف" else "Reset graph zoom",
                            tint = VoidemPrimaryAccent
                        )
                    }
                }
            }

            if (onRunAiAutoLink != null) {
                val isLinking = autoLinkState?.isRunning == true
                Button(
                    onClick = onRunAiAutoLink,
                    enabled = !isLinking && state.obsidianNotes.size >= 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("graph_ai_autolink_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemNeonCyan,
                        contentColor = VoidemOnAccent
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isLinking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = VoidemOnAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isLinking) {
                            if (isFa) "در حال کشف پیوندهای معنایی با Gemini 4..." else "Discovering Semantic Links with Gemini 4..."
                        } else {
                            if (isFa) "اتصال خودکار هوشمند یادداشت‌ها (AI Auto-Link)" else "AI Auto-Link Notes with Gemini 4"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }

                autoLinkState?.lastError?.let { err ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("graph_autolink_error_banner"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemDanger.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = err,
                            color = VoidemDanger,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                val summaryText = if (isFa) autoLinkState?.lastSummaryFa.orEmpty() else autoLinkState?.lastSummaryEn.orEmpty()
                if (summaryText.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("graph_autolink_summary_banner"),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSuccess.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = summaryText,
                                color = VoidemSuccess,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily
                            )
                            autoLinkState?.recentSuggestions?.take(3)?.forEach { s ->
                                Text(
                                    text = "• ${s.sourceTitle} → ${s.wikiLinkTag}${if (s.rationale.isNotBlank()) " — ${s.rationale}" else ""}",
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }
            }

            // Category Filter Chips
            val filters = listOf(
                "ALL" to (if (isFa) "همه" else "All"),
                "SUBSYSTEM" to (if (isFa) "بخش‌ها" else "Subsystems"),
                "OBSIDIAN" to (if (isFa) "یادداشت‌ها" else "Notes"),
                "MCP" to (if (isFa) "ابزارها" else "Tools")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filters.forEach { (key, label) ->
                    val active = filterCategory == key
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { filterCategory = key }
                            .testTag("graph_filter_${key.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) VoidemPrimaryAccent.copy(alpha = 0.22f) else VoidemSurfaceElevated
                    ) {
                        Text(
                            text = label,
                            color = if (active) VoidemPrimaryAccent else VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Multi-touch Zoomable & Pannable Graph Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                VoidemSurfaceElevated.copy(alpha = 0.7f),
                                VoidemBackground
                            )
                        )
                    )
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.65f, 2.8f)
                            panOffset = Offset(
                                x = (panOffset.x + pan.x).coerceIn(-350f, 350f),
                                y = (panOffset.y + pan.y).coerceIn(-250f, 250f)
                            )
                        }
                    }
                    .pointerInput(visibleNodes, scale, panOffset) {
                        detectTapGestures { tap ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val cx = w / 2f
                            val cy = h / 2f
                            val hit = visibleNodes.minByOrNull { node ->
                                val px = cx + (node.normX * w - cx) * scale + panOffset.x
                                val py = cy + (node.normY * h - cy) * scale + panOffset.y
                                hypot(tap.x - px, tap.y - py)
                            }
                            if (hit != null) {
                                selectedNode = hit
                            }
                        }
                    }
                    .testTag("zoomable_knowledge_graph_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f

                    fun project(node: ConstellationNode): Offset {
                        val x = cx + (node.normX * w - cx) * scale + panOffset.x
                        val y = cy + (node.normY * h - cy) * scale + panOffset.y
                        return Offset(x, y)
                    }

                    val nodeMap = visibleNodes.associateBy { it.id }

                    // Subtle orbital guides
                    drawCircle(
                        color = VoidemBorderSubtle.copy(alpha = 0.35f),
                        radius = (minOf(w, h) * 0.24f) * scale,
                        center = Offset(cx + panOffset.x, cy + panOffset.y),
                        style = Stroke(width = 1.5f)
                    )
                    drawCircle(
                        color = VoidemBorderSubtle.copy(alpha = 0.22f),
                        radius = (minOf(w, h) * 0.41f) * scale,
                        center = Offset(cx + panOffset.x, cy + panOffset.y),
                        style = Stroke(width = 1.2f)
                    )

                    // Draw edges (glowing cyan for semantic note-to-note WikiLinks)
                    visibleEdges.forEach { edge ->
                        val from = nodeMap[edge.fromId] ?: return@forEach
                        val to = nodeMap[edge.toId] ?: return@forEach
                        val isHighlighted = selectedNode?.id == from.id || selectedNode?.id == to.id
                        val edgeColor = when {
                            edge.isSemanticWikiEdge && isHighlighted -> VoidemNeonCyan
                            edge.isSemanticWikiEdge -> VoidemNeonCyan.copy(alpha = 0.72f)
                            isHighlighted -> VoidemPrimaryAccent.copy(alpha = 0.85f)
                            else -> VoidemMutedText.copy(alpha = 0.35f)
                        }
                        drawLine(
                            color = edgeColor,
                            start = project(from),
                            end = project(to),
                            strokeWidth = when {
                                edge.isSemanticWikiEdge && isHighlighted -> 4.0f
                                edge.isSemanticWikiEdge -> 2.6f
                                isHighlighted -> 3.0f
                                else -> 1.5f
                            },
                            cap = StrokeCap.Round
                        )
                    }

                    // Draw nodes
                    visibleNodes.forEach { node ->
                        val p = project(node)
                        val isSel = selectedNode?.id == node.id
                        val baseRadius = when (node.id) {
                            "core_omni" -> 16f
                            else -> if (node.category == "SUBSYSTEM") 12f else 9f
                        } * scale.coerceIn(0.8f, 1.5f)

                        // Halo glow
                        drawCircle(
                            color = node.color.copy(alpha = if (isSel) 0.38f else 0.16f),
                            radius = baseRadius * (if (isSel) 2.0f else 1.5f),
                            center = p
                        )
                        // Core node
                        drawCircle(
                            color = node.color,
                            radius = baseRadius,
                            center = p
                        )
                        if (isSel) {
                            drawCircle(
                                color = Color.White,
                                radius = baseRadius + 3f,
                                center = p,
                                style = Stroke(width = 2.4f)
                            )
                        }
                    }
                }

                // Helper overlay hint
                Text(
                    text = if (isFa) "زوم دو انگشتی و لمس گره" else "Pinch-zoom, pan & tap any node",
                    color = VoidemMutedText,
                    fontSize = 9.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                )
            }

            // Selected Node Inspector Bar
            selectedNode?.let { node ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("graph_selected_node_inspector"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemBackground,
                    border = BorderStroke(1.dp, node.color.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VoidemBadge(text = node.category, color = node.color)
                                Text(
                                    text = node.label,
                                    color = VoidemPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = node.subtitle,
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val noteId = node.sourceNoteId
                                    if (noteId != null && onSelectNoteById != null) {
                                        onSelectNoteById(noteId)
                                    } else {
                                        onNavigateToScreen(node.targetScreen)
                                    }
                                }
                                .testTag("graph_jump_to_node_button"),
                            shape = RoundedCornerShape(10.dp),
                            color = node.color.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, node.color.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isFa) "بازکردن" else "Open",
                                    color = node.color,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = if (isFa) "باز کردن هدف گره" else "Open node target",
                                    tint = node.color,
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

@Composable
fun LiveTelemetryAnalyticsChartsCard(
    state: MainUiState,
    history: List<TelemetryHistorySample>,
    modifier: Modifier = Modifier
) {
    val isFa = state.isPersian
    var selectedTab by remember { mutableIntStateOf(0) }
    val samples = remember(history, state.deviceHardwareTelemetry.batteryPercent) {
        if (history.size >= 4) history else listOf(
            TelemetryHistorySample("T-4", (state.deviceHardwareTelemetry.batteryPercent + 4).coerceAtMost(100), 118, 42, 340),
            TelemetryHistorySample("T-3", (state.deviceHardwareTelemetry.batteryPercent + 3).coerceAtMost(100), 124, 51, 315),
            TelemetryHistorySample("T-2", (state.deviceHardwareTelemetry.batteryPercent + 2).coerceAtMost(100), 112, 64, 290),
            TelemetryHistorySample("T-1", (state.deviceHardwareTelemetry.batteryPercent + 1).coerceAtMost(100), 104, 78, 265),
            TelemetryHistorySample("NOW", state.deviceHardwareTelemetry.batteryPercent.coerceIn(5, 100), 96, state.sqliteStudioSnapshot.totalIndexedRows.coerceAtLeast(85), 240)
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_telemetry_analytics_charts_card"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = if (isFa) "نمودارهای تحلیلی زنده" else "Live Analytics Charts",
                        tint = VoidemSecondaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isFa) "نمودارهای زنده باتری، حافظه و عملکرد اپ‌ها" else "Live Battery, Memory & AI App Charts",
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "BAT ${state.deviceHardwareTelemetry.batteryPercent}% • ${state.steroidsPowerProfile.name} • ${state.installedAiApps.size} APPS",
                            color = VoidemSecondaryAccent,
                            fontSize = 9.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
                VoidemBadge(text = "LIVE 60FPS", color = VoidemSuccess)
            }

            // Tab selector
            val tabs = listOf(
                if (isFa) "باتری و پروفایل" else "Battery",
                if (isFa) "رم و SQLite" else "RAM & SQLite",
                if (isFa) "سلامت ۹+ اپ AI" else "9+ AI Apps"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tabs.forEachIndexed { idx, title ->
                    val active = selectedTab == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedTab = idx }
                            .testTag("telemetry_chart_tab_$idx"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) VoidemSecondaryAccent.copy(alpha = 0.22f) else VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, if (active) VoidemSecondaryAccent else VoidemBorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                color = if (active) VoidemSecondaryAccent else VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Chart Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VoidemBackground)
                    .padding(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        // Battery Sparkline Curve
                        val values = samples.map { it.batteryPercent.toFloat() }
                        SparklineTelemetryCanvas(
                            values = values,
                            maxValue = 100f,
                            lineColor = VoidemSuccess,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    1 -> {
                        // RAM + SQLite Footprint Curve
                        val values = samples.map { it.memoryUsedMb.toFloat() }
                        val maxMem = (values.maxOrNull() ?: 160f).coerceAtLeast(160f)
                        SparklineTelemetryCanvas(
                            values = values,
                            maxValue = maxMem,
                            lineColor = VoidemPrimaryAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    else -> {
                        // 9+ AI Apps Selector Reliability Bar Chart
                        val apps = state.installedAiApps.take(9)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (apps.isEmpty()) return@Canvas
                            val slotWidth = size.width / apps.size
                            val barWidth = (slotWidth * 0.56f).coerceAtLeast(10f)
                            apps.forEachIndexed { idx, app ->
                                val ratio = (app.selectorConfidence.coerceIn(20, 100) / 100f)
                                val barHeight = size.height * ratio
                                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                                val y = size.height - barHeight
                                val barColor = when {
                                    app.selectorConfidence >= 95 -> VoidemSuccess
                                    app.selectorConfidence >= 80 -> VoidemPrimaryAccent
                                    else -> VoidemWarning
                                }
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                when (selectedTab) {
                    0 -> {
                        Text(
                            text = if (isFa) "باتری: ${state.deviceHardwareTelemetry.batteryPercent}٪ • ${if (state.deviceHardwareTelemetry.isCharging) "در حال شارژ" else "باتری"}" else "Battery: ${state.deviceHardwareTelemetry.batteryPercent}%",
                            color = VoidemSuccess,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                        Text(
                            text = "PROFILE: ${state.steroidsPowerProfile.name}",
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                    }

                    1 -> {
                        Text(
                            text = "SQLITE FTS4 ROWS: ${state.sqliteStudioSnapshot.totalIndexedRows}",
                            color = VoidemPrimaryAccent,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                        Text(
                            text = "LATENCY: ${state.performanceTelemetry.avgQueryLatencyUs}μs",
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                    }

                    else -> {
                        val avgHealth = state.installedAiApps.map { it.selectorConfidence }.average().toInt()
                        Text(
                            text = if (isFa) "میانگین سلامت سلکتور: $avgHealth٪" else "Avg Selector Health: $avgHealth%",
                            color = VoidemSuccess,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                        Text(
                            text = "${state.installedAiApps.size} AI APPS MONITORED",
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SparklineTelemetryCanvas(
    values: List<Float>,
    maxValue: Float,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val stepX = size.width / (values.size - 1)
        val linePath = Path()
        val fillPath = Path()
        val points = values.mapIndexed { idx, v ->
            val ratio = (v / maxValue).coerceIn(0.05f, 1f)
            Offset(idx * stepX, size.height - (size.height * ratio))
        }

        // Horizontal grid lines
        for (g in 1..3) {
            val gy = size.height * (g / 4f)
            drawLine(
                color = VoidemBorderSubtle.copy(alpha = 0.4f),
                start = Offset(0f, gy),
                end = Offset(size.width, gy),
                strokeWidth = 1f
            )
        }

        val firstPoint = points.firstOrNull() ?: return@Canvas
        val lastPoint = points.lastOrNull() ?: firstPoint
        linePath.moveTo(firstPoint.x, firstPoint.y)
        fillPath.moveTo(firstPoint.x, size.height)
        fillPath.lineTo(firstPoint.x, firstPoint.y)

        points.drop(1).forEach { pt ->
            linePath.lineTo(pt.x, pt.y)
            fillPath.lineTo(pt.x, pt.y)
        }
        fillPath.lineTo(lastPoint.x, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.35f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round)
        )
        points.forEach { pt ->
            drawCircle(color = VoidemBackground, radius = 6f, center = pt)
            drawCircle(color = lineColor, radius = 4f, center = pt)
        }
    }
}
