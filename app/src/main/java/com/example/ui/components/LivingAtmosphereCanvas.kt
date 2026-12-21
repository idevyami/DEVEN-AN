package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.SpatialPlaceMode
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSurface

/**
 * Intentionally clean no-op canvas replacing the legacy galaxy/particle field
 * to maintain a calm Linear / Apple iOS matte workspace background.
 */
@Composable
fun LivingAtmosphereCanvas(
    spatialMode: SpatialPlaceMode,
    isActiveExecution: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    // Clean matte background is provided directly by Scaffold containerColor (VoidemBackground).
}

/**
 * Clean minimal status strip (retained for API compatibility, free of sci-fi/frequency clutter).
 */
@Composable
fun SpatialPlaceRitualBanner(
    spatialMode: SpatialPlaceMode,
    isPersian: Boolean,
    particlesEnabled: Boolean,
    statusBanner: String,
    onCycleSpatialMode: () -> Unit,
    onToggleParticles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = VoidemSurface,
        border = BorderStroke(1.dp, VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCycleSpatialMode)
                    .padding(vertical = 2.dp)
                    .testTag("spatial_place_cycle_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(VoidemPrimaryAccent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPersian) spatialMode.subtitleFa else spatialMode.subtitleEn,
                    color = VoidemSecondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = AppFontFamily,
                    maxLines = 1
                )
            }
        }
    }
}
