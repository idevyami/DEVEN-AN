package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.L
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated

/**
 * Clean Apple iOS / ChatGPT Minimal Surface Panel.
 * Uses subtle surface-elevation contrast instead of heavy border cages.
 */
@Composable
fun VoidemPanel(
    modifier: Modifier = Modifier,
    accentColor: Color = VoidemBorderSubtle,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.986f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "panel_tactile_scale"
    )

    val cardModifier = if (onClick != null) {
        modifier
            .scale(scale)
            .clip(shape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
    } else {
        modifier
    }

    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = VoidemSurface),
        border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
        elevation = CardDefaults.cardElevation(defaultElevation = if (L.isDarkTheme) 0.dp else 1.5.dp)
    ) {
        Box(modifier = Modifier.padding(18.dp)) {
            content()
        }
    }
}

@Composable
fun VoidemSectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    accentColor: Color = VoidemPrimaryAccent
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = if (L.isDarkTheme) 0.15f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                color = VoidemPrimaryText,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            VoidemBadge(
                text = badgeText,
                color = accentColor
            )
        }
    }
}

@Composable
fun VoidemStatCard(
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    title: String = "",
    label: String = title,
    subtext: String = "",
    accentColor: Color = VoidemPrimaryAccent,
    onClick: (() -> Unit)? = null
) {
    val displayLabel = if (label.isNotBlank()) label else title
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "stat_card_scale"
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interactionSource, indication = null) { onClick() }
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(16.dp),
        color = VoidemSurfaceElevated,
        shadowElevation = if (L.isDarkTheme) 0.dp else 0.5.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayLabel,
                    color = VoidemSecondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = if (L.isDarkTheme) 0.16f else 0.11f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                color = VoidemPrimaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtext.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtext,
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = AppFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun VoidemBadge(
    text: String,
    modifier: Modifier = Modifier,
    accentColor: Color = VoidemPrimaryAccent,
    color: Color = accentColor
) {
    val effectiveColor = if (accentColor != VoidemPrimaryAccent) accentColor else color
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = effectiveColor.copy(alpha = if (L.isDarkTheme) 0.15f else 0.10f)
    ) {
        Text(
            text = text,
            color = effectiveColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = AppFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun VoidemEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionButtonText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(VoidemPrimaryAccent.copy(alpha = if (L.isDarkTheme) 0.15f else 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VoidemPrimaryAccent,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            color = VoidemPrimaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFontFamily
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = VoidemSecondaryText,
            fontSize = 13.sp,
            fontFamily = AppFontFamily
        )
        if (!actionButtonText.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onActionClick,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VoidemPrimaryAccent)
            ) {
                Text(
                    text = actionButtonText,
                    color = VoidemPrimaryAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFontFamily
                )
            }
        }
    }
}

/**
 * Clean Borderless Apple iOS Minimal Page Header (zero box cage).
 */
@Composable
fun VoidemScreenGuideBanner(
    titleFa: String,
    titleEn: String,
    subtitleFa: String,
    subtitleEn: String,
    isPersian: Boolean,
    accentColor: Color = VoidemPrimaryAccent,
    icon: ImageVector = Icons.Default.AutoAwesome,
    modifier: Modifier = Modifier
) {
    val isPro = L.isAdvancedProMode
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isPersian) titleFa else titleEn,
                color = VoidemPrimaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (isPersian) subtitleFa else subtitleEn,
                color = VoidemSecondaryText,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                fontFamily = AppFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { L.isAdvancedProMode = !L.isAdvancedProMode },
            shape = RoundedCornerShape(12.dp),
            color = if (isPro) accentColor.copy(alpha = 0.16f) else VoidemSurface
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = if (isPro) accentColor else VoidemSecondaryText,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isPro) {
                        if (isPersian) "تخصصی" else "Pro"
                    } else {
                        if (isPersian) "ساده" else "Simple"
                    },
                    color = if (isPro) accentColor else VoidemSecondaryText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFontFamily
                )
            }
        }
    }
}

/**
 * Clean Progressive Disclosure Accordion Container (Flat iOS Grouped Style).
 */
@Composable
fun VoidemExpandableProSection(
    titleFa: String,
    titleEn: String,
    isPersian: Boolean,
    subtitleFa: String = if (isPersian) "برای مشاهده ابزارها و جزئیات فنی لمس کنید" else "Tap to expand advanced options",
    subtitleEn: String = "Tap to expand advanced options",
    badgeText: String = "",
    accentColor: Color = VoidemSecondaryAccent,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var manualExpanded by remember { mutableStateOf(false) }
    val isExpanded = L.isAdvancedProMode || manualExpanded
    val effectiveBadge = when {
        badgeText.isBlank() -> if (isPersian) "جزئیات فنی" else "Advanced"
        isPersian && badgeText.equals("PRO OPS", ignoreCase = true) -> "ابزارهای فنی"
        else -> badgeText
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable { manualExpanded = !isExpanded },
            shape = RoundedCornerShape(18.dp),
            color = VoidemSurface,
            border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (L.isDarkTheme) 0.dp else 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VoidemBadge(
                            text = effectiveBadge,
                            color = accentColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPersian) titleFa else titleEn,
                            color = VoidemPrimaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if ((isPersian && subtitleFa.isNotBlank()) || (!isPersian && subtitleEn.isNotBlank())) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = if (isPersian) subtitleFa else subtitleEn,
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(VoidemSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = VoidemSecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

/**
 * Clean Apple iOS Sheet Modal Dialog.
 */
@Composable
fun DevenDetailBottomSheetModal(
    titleFa: String,
    titleEn: String,
    subtitleFa: String,
    subtitleEn: String,
    isPersian: Boolean,
    accentColor: Color = VoidemPrimaryAccent,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(24.dp))
                .testTag("deven_detail_bottom_sheet_modal"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = if (L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (L.isDarkTheme) 0.dp else 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(VoidemBorderSubtle)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) titleFa else titleEn,
                            color = VoidemPrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isPersian) subtitleFa else subtitleEn,
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_detail_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن" else "Close",
                            tint = VoidemSecondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.6f))

                content()
            }
        }
    }
}
