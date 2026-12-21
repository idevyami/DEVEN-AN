package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.ConsoleSlashCommand
import com.example.models.Wave17Catalog
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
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
 * Pure filter helper exposed for unit testing and UI rendering.
 */
fun filterConsoleSlashCommands(
    rawInput: String,
    catalog: List<ConsoleSlashCommand> = Wave17Catalog.consoleSlashCommands
): List<ConsoleSlashCommand> {
    val trimmed = rawInput.trimStart()
    if (!trimmed.startsWith("/") || trimmed.contains(" ")) return emptyList()
    val query = trimmed.lowercase()
    if (query == "/") return catalog
    val token = query.removePrefix("/")
    return catalog.filter { cmd ->
        cmd.command.lowercase().startsWith(query) ||
            cmd.titleEn.lowercase().contains(token) ||
            cmd.titleFa.contains(token) ||
            cmd.categoryBadge.lowercase().contains(token)
    }
}

/**
 * Wave 17 interactive floating Slash-Command Autocomplete Menu positioned directly above the Console chat composer.
 */
@Composable
fun ConsoleSlashCommandPalettePopup(
    commandInput: String,
    isPersian: Boolean,
    isDarkTheme: Boolean,
    onSelectCommand: (ConsoleSlashCommand) -> Unit,
    modifier: Modifier = Modifier
) {
    val matchingCommands = remember(commandInput) {
        filterConsoleSlashCommands(commandInput)
    }
    val visible = matchingCommands.isNotEmpty()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("console_slash_palette_popup"),
            shape = RoundedCornerShape(18.dp),
            color = VoidemSurface,
            border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.35f)),
            shadowElevation = if (isDarkTheme) 4.dp else 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPersian) "پالت دستورات سریع اسلش (/)" else "Quick Slash Commands (/)",
                        color = VoidemPrimaryAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) "${matchingCommands.size} دستور" else "${matchingCommands.size} commands",
                        color = VoidemMutedText,
                        fontSize = 10.5.sp,
                        fontFamily = MonoFontFamily
                    )
                }

                HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.7f))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .testTag("console_slash_suggestions_row")
                ) {
                    items(matchingCommands, key = { it.command }) { item ->
                        val (icon, accent) = slashCommandIconAndAccent(item.command)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable { onSelectCommand(item) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("slash_chip_${item.command.removePrefix("/")}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = if (isPersian) item.titleFa else item.titleEn,
                                    tint = accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.command,
                                        color = accent,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    )
                                    Text(
                                        text = if (isPersian) item.titleFa else item.titleEn,
                                        color = VoidemPrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = AppFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (isPersian) item.descriptionFa else item.descriptionEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = VoidemSurfaceElevated
                            ) {
                                Text(
                                    text = if (item.executesImmediately) {
                                        if (isPersian) "اجرا" else "RUN"
                                    } else {
                                        item.categoryBadge
                                    },
                                    color = if (item.executesImmediately) VoidemSuccess else VoidemSecondaryText,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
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
private fun slashCommandIconAndAccent(command: String): Pair<ImageVector, Color> = when (command) {
    "/web" -> Icons.Default.Language to VoidemSecondaryAccent
    "/daily" -> Icons.Default.Today to VoidemNeonCyan
    "/task" -> Icons.Default.AddTask to VoidemWarning
    "/vault", "/note" -> Icons.Default.Bookmark to VoidemSuccess
    "/debate" -> Icons.Default.Group to VoidemPrimaryAccent
    "/code" -> Icons.Default.Code to VoidemNeonCyan
    "/imagine" -> Icons.Default.Brush to VoidemSecondaryAccent
    "/skill" -> Icons.Default.Bolt to VoidemWarning
    "/artemis" -> Icons.Default.SmartToy to VoidemNeonCyan
    "/project" -> Icons.Default.Folder to VoidemWarning
    "/clear" -> Icons.Default.CleaningServices to VoidemDanger
    "/help" -> Icons.AutoMirrored.Filled.HelpOutline to VoidemSecondaryText
    else -> Icons.Default.AutoAwesome to VoidemPrimaryAccent
}
