package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CapabilityAuditEntry
import com.example.core.CapabilityTruthMatrix
import com.example.core.CapabilityVerificationStatus
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEvent
import com.example.core.ProjectContextSnapshot
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemInfo
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Developer Diagnostics truth matrix surfacing honest LIVE / PARTIAL / NEEDS_DEVICE_QA /
 * SIMULATED status for every core capability, isolated project context health, and the
 * live DevenSystemEventBus audit stream.
 */
@Composable
fun CapabilityTruthMatrixCard(
    isPersian: Boolean,
    isDarkTheme: Boolean,
    contextSnapshot: ProjectContextSnapshot?,
    recentEvents: List<DevenSystemEvent>,
    modifier: Modifier = Modifier,
    entries: List<CapabilityAuditEntry> = CapabilityTruthMatrix.entries
) {
    var selectedStatus by remember { mutableStateOf<CapabilityVerificationStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showEventFeed by remember { mutableStateOf(false) }

    val summary = remember(entries) { CapabilityTruthMatrix.summarize(entries) }
    val filteredEntries = remember(entries, selectedStatus, searchQuery) {
        CapabilityTruthMatrix.filter(
            statusFilter = selectedStatus,
            query = searchQuery,
            list = entries
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("capability_truth_matrix_card"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.FactCheck,
                    contentDescription = if (isPersian) "ماتریس وضعیت واقعی قابلیت‌ها" else "Capability Truth Matrix",
                    tint = VoidemPrimaryAccent,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) "ماتریس وضعیت واقعی قابلیت‌ها" else "Capability Truth Matrix",
                        color = VoidemPrimaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) {
                            "${summary.liveCount} واقعی • ${summary.partialCount} نیمه‌عملیاتی • ${summary.needsDeviceQaCount} نیازمند تست گوشی • ${summary.simulatedCount} شبیه‌ساز"
                        } else {
                            "${summary.liveCount} live • ${summary.partialCount} partial • ${summary.needsDeviceQaCount} device QA • ${summary.simulatedCount} simulated"
                        },
                        color = VoidemSecondaryText,
                        fontSize = 11.5.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }

            if (contextSnapshot != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(0.5.dp, VoidemBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("truth_matrix_context_summary")
                ) {
                    Text(
                        text = if (isPersian) {
                            "زمینه ایزوله فعال: ${contextSnapshot.projectName} • ${contextSnapshot.openTasks.size} وظیفه باز • ${contextSnapshot.excludedForeignItemsCount} مورد پروژه دیگر فیلتر شده"
                        } else {
                            "Isolated Context: ${contextSnapshot.projectName} • ${contextSnapshot.openTasks.size} open tasks • ${contextSnapshot.excludedForeignItemsCount} foreign items filtered"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 11.5.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("truth_matrix_search_input"),
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = if (isPersian) "جستجوی قابلیت" else "Search capabilities",
                        tint = VoidemSecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                },
                placeholder = {
                    Text(
                        text = if (isPersian) "جستجو در قابلیت‌ها و وضعیت..." else "Filter capabilities or evidence...",
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VoidemPrimaryAccent,
                    unfocusedBorderColor = VoidemBorderSubtle,
                    focusedContainerColor = VoidemBackground,
                    unfocusedContainerColor = VoidemBackground
                )
            )

            val filterOptions = listOf<CapabilityVerificationStatus?>(
                null,
                CapabilityVerificationStatus.LIVE,
                CapabilityVerificationStatus.PARTIAL,
                CapabilityVerificationStatus.NEEDS_DEVICE_QA,
                CapabilityVerificationStatus.SIMULATED
            )

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("truth_matrix_filter_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(filterOptions, key = { it?.name ?: "ALL" }) { option ->
                    val isSelected = selectedStatus == option
                    val accent = if (option == null) VoidemPrimaryAccent else statusColor(option)
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedStatus = option }
                            .testTag("truth_matrix_filter_${option?.name?.lowercase() ?: "all"}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) accent.copy(alpha = 0.2f) else VoidemSurfaceElevated,
                        border = BorderStroke(
                            width = if (isSelected) 1.dp else 0.5.dp,
                            color = if (isSelected) accent else VoidemBorderSubtle
                        )
                    ) {
                        Text(
                            text = when {
                                option == null && isPersian -> "همه (${summary.total})"
                                option == null -> "ALL (${summary.total})"
                                isPersian -> option.badgeFa
                                else -> option.badgeEn
                            },
                            color = if (isSelected) accent else VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                Text(
                    text = if (isPersian) "موردی با این فیلتر پیدا نشد." else "No capabilities match the current filter.",
                    color = VoidemMutedText,
                    fontSize = 12.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .testTag("truth_matrix_empty_state")
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredEntries.forEach { entry ->
                        CapabilityAuditRow(
                            entry = entry,
                            isPersian = isPersian
                        )
                    }
                }
            }

            HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.6f))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showEventFeed = !showEventFeed }
                    .testTag("truth_matrix_toggle_events_button"),
                shape = RoundedCornerShape(12.dp),
                color = VoidemSurfaceElevated
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPersian) {
                            "جریان رویدادهای هسته (${recentEvents.size})"
                        } else {
                            "System Event Stream (${recentEvents.size})"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily
                    )
                    Icon(
                        imageVector = if (showEventFeed) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isPersian) "نمایش یا مخفی کردن رویدادها" else "Toggle system event stream",
                        tint = VoidemSecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (showEventFeed) {
                if (recentEvents.isEmpty()) {
                    Text(
                        text = if (isPersian) "هنوز رویدادی ثبت نشده است." else "No system events emitted yet.",
                        color = VoidemMutedText,
                        fontSize = 11.5.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.testTag("truth_matrix_events_empty")
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("truth_matrix_events_list")
                    ) {
                        recentEvents.take(8).forEach { event ->
                            val sevColor = when (event.severity) {
                                DevenEventSeverity.ERROR -> VoidemDanger
                                DevenEventSeverity.WARNING -> VoidemWarning
                                DevenEventSeverity.INFO -> VoidemInfo
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoidemBackground,
                                border = BorderStroke(0.5.dp, sevColor.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isPersian) event.type.labelFa else event.type.labelEn,
                                            color = sevColor,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily
                                        )
                                        Text(
                                            text = event.source,
                                            color = VoidemMutedText,
                                            fontSize = 10.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                    Text(
                                        text = if (isPersian) event.messageFa else event.messageEn,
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
}

@Composable
private fun CapabilityAuditRow(
    entry: CapabilityAuditEntry,
    isPersian: Boolean
) {
    val badgeColor = statusColor(entry.status)
    var expanded by remember(entry.id) { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
            .testTag("truth_matrix_item_${entry.id}"),
        shape = RoundedCornerShape(14.dp),
        color = VoidemBackground,
        border = BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) entry.titleFa else entry.titleEn,
                        color = VoidemPrimaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFontFamily,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isPersian) entry.categoryFa else entry.categoryEn,
                        color = VoidemMutedText,
                        fontSize = 10.5.sp,
                        fontFamily = AppFontFamily
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                VoidemBadge(
                    text = if (isPersian) entry.status.badgeFa else entry.status.badgeEn,
                    color = badgeColor
                )
            }

            Text(
                text = if (isPersian) entry.truthSourceFa else entry.truthSourceEn,
                color = VoidemSecondaryText,
                fontSize = 11.5.sp,
                fontFamily = AppFontFamily
            )

            if (expanded) {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isPersian) {
                            "چک‌لیست تست گوشی واقعی: ${entry.physicalTestChecklistFa}"
                        } else {
                            "Physical Device QA: ${entry.physicalTestChecklistEn}"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

private fun statusColor(status: CapabilityVerificationStatus): Color = when (status) {
    CapabilityVerificationStatus.LIVE -> VoidemSuccess
    CapabilityVerificationStatus.PARTIAL -> VoidemInfo
    CapabilityVerificationStatus.NEEDS_DEVICE_QA -> VoidemWarning
    CapabilityVerificationStatus.SIMULATED -> VoidemSecondaryText
    CapabilityVerificationStatus.BROKEN -> VoidemDanger
    CapabilityVerificationStatus.NOT_IMPLEMENTED -> VoidemMutedText
}
