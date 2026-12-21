package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.models.DisplayDensityMode

/**
 * Shared spacing and rhythm tokens driven by the persisted [DisplayDensityMode].
 * Keeps comfortable and compact density gentle and consistent across Console,
 * Projects, and Vault while strictly preserving 48.dp minimum touch targets.
 */
@Immutable
data class DevenSpacingTokens(
    val isCompact: Boolean,
    val screenPadding: Dp,
    val sectionGap: Dp,
    val cardInnerPadding: Dp,
    val itemGap: Dp,
    val rowGap: Dp,
    val minTouchTarget: Dp = 48.dp
) {
    companion object {
        val Comfortable = DevenSpacingTokens(
            isCompact = false,
            screenPadding = 16.dp,
            sectionGap = 12.dp,
            cardInnerPadding = 14.dp,
            itemGap = 10.dp,
            rowGap = 8.dp
        )

        val Compact = DevenSpacingTokens(
            isCompact = true,
            screenPadding = 12.dp,
            sectionGap = 8.dp,
            cardInnerPadding = 10.dp,
            itemGap = 6.dp,
            rowGap = 6.dp
        )

        fun forMode(mode: DisplayDensityMode): DevenSpacingTokens =
            if (mode == DisplayDensityMode.COMPACT) Compact else Comfortable
    }
}

@Composable
fun rememberDevenSpacingTokens(mode: DisplayDensityMode): DevenSpacingTokens =
    remember(mode) { DevenSpacingTokens.forMode(mode) }
