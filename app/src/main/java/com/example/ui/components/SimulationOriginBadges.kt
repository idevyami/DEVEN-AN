package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Compact high-contrast pill badge visually distinguishing simulated / diagnostic
 * triggers and outputs from live production system actions.
 */
@Composable
fun SimulationOriginBadge(
    isPersian: Boolean,
    labelOverride: String? = null,
    testTag: String = "simulation_origin_badge",
    modifier: Modifier = Modifier
) {
    val label = labelOverride ?: if (isPersian) {
        "حالت آزمایشی • SIMULATION"
    } else {
        "SIMULATION MODE • DEMO"
    }
    Surface(
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Science,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            )
        }
    }
}

/**
 * Explicit banner rendered above simulated/diagnostic panels so operators can never
 * mistake simulated outputs or stress runs for real device or external AI responses.
 */
@Composable
fun SimulationNoticeBanner(
    isPersian: Boolean,
    detailFa: String = "خروجی این بخش شبیه‌سازی آزمایشی است و به‌عنوان داده زنده روی سیستم اعمال نمی‌شود.",
    detailEn: String = "Outputs in this panel are diagnostic simulations and are not treated as live execution data.",
    testTag: String = "simulation_notice_banner",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Science,
                contentDescription = if (isPersian) "نشانگر حالت آزمایشی" else "Simulation mode notice",
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isPersian) "حالت آزمایشی • SIMULATION MODE" else "SIMULATION MODE • DIAGNOSTIC ONLY",
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isPersian) detailFa else detailEn,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

/**
 * Live Gemini 4 connection badge for the primary conversational console and live AI panels.
 */
@Composable
fun LiveGeminiBadge(
    isPersian: Boolean,
    isStreaming: Boolean,
    usedFallback: Boolean = false,
    testTag: String = "live_gemini_badge",
    modifier: Modifier = Modifier
) {
    val label = when {
        isStreaming && isPersian -> "GEMINI 4 LIVE • در حال پاسخ..."
        isStreaming -> "GEMINI 4 LIVE • STREAMING..."
        usedFallback && isPersian -> "GEMINI 4 FAILOVER • پشتیبان فعال"
        usedFallback -> "GEMINI 4 FAILOVER"
        isPersian -> "GEMINI 4 LIVE • متصل"
        else -> "GEMINI 4 LIVE"
    }
    val containerColor = if (usedFallback && !isStreaming) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (usedFallback && !isStreaming) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val borderColor = if (usedFallback && !isStreaming) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    }
    Surface(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(testTag),
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = contentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            )
        }
    }
}
