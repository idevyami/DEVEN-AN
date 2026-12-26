package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nativeops.SkillNotificationAndDigestManager
import com.example.skills.RecordedSkill
import com.example.skills.SkillAppEventType
import com.example.skills.SkillBackgroundRunLog
import com.example.skills.SkillTriggerMode
import com.example.skills.SkillTriggerSchedule
import com.example.ui.components.SimulationOriginBadge
import com.example.ui.components.VoidemBadge
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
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
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillSchedulerWorkManagerSection(
    context: Context,
    isPersian: Boolean,
    recordedSkills: List<RecordedSkill>,
    preselectedSkillId: String?,
    schedules: List<SkillTriggerSchedule>,
    runLogs: List<SkillBackgroundRunLog>,
    onCreateSchedule: (
        skillId: String,
        mode: SkillTriggerMode,
        appEvent: SkillAppEventType?,
        hour: Int,
        minute: Int,
        intervalMins: Long,
        delayMins: Long,
        requiresCharging: Boolean,
        requiresWifi: Boolean,
        requiresBatteryNotLow: Boolean
    ) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onRunScheduleNow: (String) -> Unit,
    onSimulateAppEvent: (SkillAppEventType) -> Unit,
    onOpenObsidianDigest: () -> Unit,
    isDeveloperDiagnosticsEnabled: Boolean = false
) {
    var selectedSkillId by remember(preselectedSkillId, recordedSkills) {
        mutableStateOf(
            preselectedSkillId?.takeIf { id -> recordedSkills.any { it.id == id } }
                ?: recordedSkills.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedMode by remember { mutableStateOf(SkillTriggerMode.DAILY_TIME) }
    var selectedEvent by remember { mutableStateOf(SkillAppEventType.ON_OMNI_SYNC_COMPLETED) }
    var targetHour by remember { mutableIntStateOf(22) }
    var targetMinute by remember { mutableIntStateOf(0) }
    var intervalMinutes by remember { mutableLongStateOf(60L) }
    var oneTimeDelayMinutes by remember { mutableLongStateOf(15L) }
    var requiresCharging by remember { mutableStateOf(false) }
    var requiresWifi by remember { mutableStateOf(false) }
    var requiresBatteryNotLow by remember { mutableStateOf(true) }
    var showAdvancedConstraints by remember { mutableStateOf(false) }

    var notificationsAllowed by remember(context) {
        mutableStateOf(SkillNotificationAndDigestManager.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsAllowed = granted
    }
    val todayDigest = remember(runLogs.size) {
        SkillNotificationAndDigestManager.loadTodayDigestNoteIfExists(context)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_workmanager_scheduler_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Android 13+ Notification Permission & Dual Digest Reporting Banner
        if (!notificationsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = VoidemWarning, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "فعال‌سازی اعلان تعاملی WorkManager" else "Enable Interactive Worker Notifications",
                            color = VoidemWarning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) "برای دریافت گزارش پس‌زمینه همراه با دکمه اجرای مجدد و توقف، مجوز اعلان را فعال کنید." else "Grant notification access to receive Run Again / Open Studio / Pause actions.",
                            color = VoidemSecondaryText,
                            fontSize = 10.sp
                        )
                    }
                    Button(
                        onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.heightIn(min = 42.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VoidemWarning, contentColor = VoidemOnAccent)
                    ) {
                        Text(if (isPersian) "اجازه" else "Allow", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Daily Obsidian Digest Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = VoidemSurface,
            border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoidemBadge(
                        text = if (isPersian) "گزارش روزانه خزانه" else "Daily Digest",
                        color = VoidemNeonCyan
                    )
                    Text(
                        text = SkillNotificationAndDigestManager.todayDigestTitle(),
                        color = VoidemSecondaryText,
                        fontSize = 10.sp,
                        fontFamily = AppFontFamily
                    )
                }
                Text(
                    text = if (todayDigest != null) {
                        if (isPersian) "گزارش روزانه اجراهای پس‌زمینه به‌روزرسانی شد (${todayDigest.folder})." else "Daily WorkManager digest active in ${todayDigest.folder}."
                    } else {
                        if (isPersian) "پس از اولین اجرای پس‌زمینه، گزارش روزانه خودکار در خزانه ایجاد می‌شود." else "Run any scheduled worker to auto-generate today's digest note."
                    },
                    color = VoidemPrimaryText,
                    fontSize = 12.sp,
                    fontFamily = AppFontFamily
                )
                Surface(
                    onClick = onOpenObsidianDigest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_obsidian_daily_digest_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null, tint = VoidemNeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) "مشاهده گزارش روزانه در خزانه" else "Open Daily Digest in Vault",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
        // 1. Trigger Builder Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = VoidemSurface,
            border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoidemBadge(
                        text = if (isPersian) "موتور زمان‌بند خودکار" else "Background Scheduler",
                        color = VoidemPrimaryAccent
                    )
                    VoidemBadge(
                        text = "${schedules.count { it.enabled }} ${if (isPersian) "فعال" else "Active"}",
                        color = VoidemSuccess
                    )
                }

                Text(
                    text = if (isPersian) "زمان‌بندی پس‌زمینه و ماشه رویداد مهارت‌ها" else "Background WorkManager Trigger Builder",
                    color = VoidemPrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = AppFontFamily
                )

                // Pick target recorded skill
                Text(
                    text = if (isPersian) "۱. انتخاب مهارت ضبط‌شده:" else "1. Select Recorded Skill:",
                    color = VoidemNeonCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recordedSkills.forEach { skill ->
                        val chosen = selectedSkillId == skill.id
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedSkillId = skill.id }
                                .testTag("sched_pick_skill_${skill.slug}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (chosen) VoidemNeonCyan.copy(alpha = 0.22f) else VoidemBackground,
                            border = BorderStroke(1.dp, if (chosen) VoidemNeonCyan else VoidemBorderSubtle)
                        ) {
                            Text(
                                text = if (isPersian) skill.titleFa.take(30) else skill.titleEn.take(30),
                                color = if (chosen) VoidemNeonCyan else VoidemPrimaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                // Pick trigger mode
                Text(
                    text = if (isPersian) "۲. نوع ماشه (زمانی یا رویداد اپ):" else "2. Trigger Mode (Time or App Event):",
                    color = VoidemPrimaryAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SkillTriggerMode.entries.forEach { mode ->
                        val chosen = selectedMode == mode
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedMode = mode }
                                .testTag("sched_mode_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (chosen) VoidemPrimaryAccent else VoidemSurfaceElevated,
                            border = BorderStroke(1.dp, if (chosen) VoidemPrimaryAccent else VoidemBorderSubtle)
                        ) {
                            Text(
                                text = if (isPersian) mode.titleFa else mode.titleEn,
                                color = if (chosen) Color.Black else VoidemPrimaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                // Mode-specific parameters
                when (selectedMode) {
                    SkillTriggerMode.DAILY_TIME -> {
                        val clockPresets = listOf(
                            Triple(7, 30, if (isPersian) "۰۷:۳۰ صبح" else "07:30 Morning"),
                            Triple(12, 0, if (isPersian) "۱۲:۰۰ ظهر" else "12:00 Noon"),
                            Triple(18, 30, if (isPersian) "۱۸:۳۰ عصر" else "18:30 Evening"),
                            Triple(22, 0, if (isPersian) "۲۲:۰۰ شب" else "22:00 Night"),
                            Triple(23, 30, if (isPersian) "۲۳:۳۰ شبانه" else "23:30 Late")
                        )
                        Text(
                            text = if (isPersian) {
                                String.format(Locale.US, "ساعت اجرای روزانه: %02d:%02d", targetHour, targetMinute)
                            } else {
                                String.format(Locale.US, "Daily Execution Clock Time: %02d:%02d", targetHour, targetMinute)
                            },
                            color = VoidemWarning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            clockPresets.forEach { (h, m, label) ->
                                val active = targetHour == h && targetMinute == m
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            targetHour = h
                                            targetMinute = m
                                        },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (active) VoidemWarning.copy(alpha = 0.24f) else VoidemBackground,
                                    border = BorderStroke(1.dp, if (active) VoidemWarning else VoidemBorderSubtle)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) VoidemWarning else VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    SkillTriggerMode.INTERVAL_PERIODIC -> {
                        val intervals = listOf(
                            15L to (if (isPersian) "هر ۱۵ دقیقه" else "Every 15m"),
                            60L to (if (isPersian) "هر ۱ ساعت" else "Every 1h"),
                            360L to (if (isPersian) "هر ۶ ساعت" else "Every 6h"),
                            720L to (if (isPersian) "هر ۱۲ ساعت" else "Every 12h"),
                            1440L to (if (isPersian) "هر ۲۴ ساعت" else "Every 24h")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            intervals.forEach { (mins, label) ->
                                val active = intervalMinutes == mins
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { intervalMinutes = mins },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (active) VoidemWarning.copy(alpha = 0.24f) else VoidemBackground,
                                    border = BorderStroke(1.dp, if (active) VoidemWarning else VoidemBorderSubtle)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) VoidemWarning else VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    SkillTriggerMode.ONE_TIME_DELAY -> {
                        val delays = listOf(
                            1L to (if (isPersian) "۱ دقیقه بعد" else "In 1 min"),
                            15L to (if (isPersian) "۱۵ دقیقه بعد" else "In 15 mins"),
                            30L to (if (isPersian) "۳۰ دقیقه بعد" else "In 30 mins"),
                            60L to (if (isPersian) "۱ ساعت بعد" else "In 1 hour")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            delays.forEach { (mins, label) ->
                                val active = oneTimeDelayMinutes == mins
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { oneTimeDelayMinutes = mins },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (active) VoidemWarning.copy(alpha = 0.24f) else VoidemBackground,
                                    border = BorderStroke(1.dp, if (active) VoidemWarning else VoidemBorderSubtle)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) VoidemWarning else VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    SkillTriggerMode.APP_EVENT -> {
                        Text(
                            text = if (isPersian) "انتخاب رویداد محرک اپلیکیشن:" else "Select Application Trigger Event:",
                            color = VoidemSecondaryAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SkillAppEventType.entries.forEach { evt ->
                                val active = selectedEvent == evt
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { selectedEvent = evt }
                                        .testTag("sched_event_${evt.name.lowercase()}"),
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (active) VoidemSecondaryAccent.copy(alpha = 0.24f) else VoidemBackground,
                                    border = BorderStroke(1.dp, if (active) VoidemSecondaryAccent else VoidemBorderSubtle)
                                ) {
                                    Text(
                                        text = if (isPersian) evt.titleFa else evt.titleEn,
                                        color = if (active) VoidemSecondaryAccent else VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AppFontFamily,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Collapsible WorkManager Advanced Battery & Wi-Fi Constraints
                val activeConstraintsCount = listOf(requiresCharging, requiresWifi, requiresBatteryNotLow).count { it }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showAdvancedConstraints = !showAdvancedConstraints }
                        .testTag("scheduler_advanced_constraints_toggle"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemBackground.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = VoidemSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPersian) {
                                    "محدودیت‌های پیشرفته باتری و Wi-Fi ($activeConstraintsCount فعال)"
                                } else {
                                    "Advanced WorkManager Constraints ($activeConstraintsCount active)"
                                },
                                color = VoidemSuccess,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                        Icon(
                            imageVector = if (showAdvancedConstraints) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = VoidemSecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showAdvancedConstraints) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConstraintToggleChip(
                            label = if (isPersian) "فقط هنگام شارژ" else "Charging Only",
                            checked = requiresCharging,
                            onToggle = { requiresCharging = !requiresCharging }
                        )
                        ConstraintToggleChip(
                            label = if (isPersian) "فقط Wi-Fi نامحدود" else "Unmetered Wi-Fi",
                            checked = requiresWifi,
                            onToggle = { requiresWifi = !requiresWifi }
                        )
                        ConstraintToggleChip(
                            label = if (isPersian) "باتری کافی باشد" else "Battery Not Low",
                            checked = requiresBatteryNotLow,
                            onToggle = { requiresBatteryNotLow = !requiresBatteryNotLow }
                        )
                    }
                }

                Button(
                    onClick = {
                        if (selectedSkillId.isNotBlank()) {
                            onCreateSchedule(
                                selectedSkillId,
                                selectedMode,
                                if (selectedMode == SkillTriggerMode.APP_EVENT) selectedEvent else null,
                                targetHour,
                                targetMinute,
                                intervalMinutes,
                                oneTimeDelayMinutes,
                                requiresCharging,
                                requiresWifi,
                                requiresBatteryNotLow
                            )
                        }
                    },
                    enabled = selectedSkillId.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("create_skill_schedule_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "ثبت و فعال‌سازی در WorkManager" else "Register WorkManager Trigger",
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }

        // 2. Active & Paused Skill Triggers List
        Text(
            text = if (isPersian) "ماشه‌ها و زمان‌بندهای ثبت‌شده (${schedules.size})" else "Configured Skill Triggers (${schedules.size})",
            color = VoidemPrimaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = AppFontFamily
        )

        if (schedules.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = VoidemSurface,
                border = BorderStroke(1.dp, VoidemBorderSubtle)
            ) {
                Text(
                    text = if (isPersian) {
                        "هنوز هیچ زمان‌بند یا ماشه رویداد پس‌زمینه‌ای ثبت نشده است. از فرم بالا یک مهارت را به ساعت روزانه، بازه دوره‌ای یا رویداد اپلیکیشن متصل کنید."
                    } else {
                        "No WorkManager triggers registered yet. Use the builder above to bind any recorded skill to a time schedule or application event."
                    },
                    color = VoidemSecondaryText,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = AppFontFamily,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            schedules.forEach { sched ->
                val detailText = when (sched.triggerMode) {
                    SkillTriggerMode.DAILY_TIME -> String.format(Locale.US, "DAILY @ %02d:%02d", sched.targetHour, sched.targetMinute)
                    SkillTriggerMode.INTERVAL_PERIODIC -> "EVERY ${sched.intervalMinutes}m"
                    SkillTriggerMode.ONE_TIME_DELAY -> "DELAY ${sched.oneTimeDelayMinutes}m"
                    SkillTriggerMode.APP_EVENT -> sched.appEventType?.let {
                        if (isPersian) it.titleFa else it.titleEn
                    } ?: "APP_EVENT"
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_item_${sched.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurface,
                    border = BorderStroke(
                        1.dp,
                        if (sched.enabled) VoidemSuccess.copy(alpha = 0.5f) else VoidemBorderSubtle
                    )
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
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VoidemBadge(text = sched.triggerMode.badge, color = VoidemPrimaryAccent)
                                    VoidemBadge(text = detailText, color = VoidemWarning)
                                    VoidemBadge(
                                        text = "${if (isPersian) "اجرا:" else "RUNS:"} ${sched.totalBackgroundRuns}",
                                        color = VoidemSuccess
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isPersian) sched.skillTitleFa else sched.skillTitleEn,
                                    color = VoidemPrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${if (isPersian) "آخرین اجرا:" else "Last run:"} ${sched.lastRunAt}",
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Switch(
                                checked = sched.enabled,
                                onCheckedChange = { onToggleSchedule(sched.id, it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = VoidemSuccess),
                                modifier = Modifier.testTag("toggle_schedule_${sched.id}")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onRunScheduleNow(sched.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("test_run_schedule_${sched.id}"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = VoidemPrimaryAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPersian) "تست فوری Worker" else "Run Worker Now",
                                    color = VoidemPrimaryAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (isDeveloperDiagnosticsEnabled && sched.triggerMode == SkillTriggerMode.APP_EVENT && sched.appEventType != null) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    SimulationOriginBadge(
                                        isPersian = isPersian,
                                        labelOverride = if (isPersian) "رویداد آزمایشی" else "SIMULATED EVENT",
                                        testTag = "sim_badge_skill_event_${sched.id}"
                                    )
                                    OutlinedButton(
                                        onClick = { onSimulateAppEvent(sched.appEventType) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("simulate_event_${sched.id}"),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.6f))
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, tint = VoidemSecondaryAccent, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isPersian) "ارسال رویداد" else "Fire Event",
                                            color = VoidemSecondaryAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { onDeleteSchedule(sched.id) },
                                modifier = Modifier.testTag("delete_schedule_${sched.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = if (isPersian) "حذف زمان‌بند" else "Delete Schedule",
                                    tint = VoidemDanger
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Background Worker Execution Log History
        if (runLogs.isNotEmpty()) {
            Text(
                text = if (isPersian) "تاریخچه اجراهای پس‌زمینه WorkManager (${runLogs.size})" else "WorkManager Background Execution History (${runLogs.size})",
                color = VoidemNeonCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = AppFontFamily
            )
            runLogs.take(8).forEach { log ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VoidemBadge(text = log.triggerSource, color = VoidemNeonCyan)
                            Text(
                                text = log.timestamp,
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                        Text(
                            text = if (isPersian) log.summaryFa else log.summaryEn,
                            color = VoidemPrimaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConstraintToggleChip(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(10.dp),
        color = if (checked) VoidemSuccess.copy(alpha = 0.22f) else VoidemBackground,
        border = BorderStroke(1.dp, if (checked) VoidemSuccess else VoidemBorderSubtle)
    ) {
        Text(
            text = if (checked) "✓ $label" else label,
            color = if (checked) VoidemSuccess else VoidemSecondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFontFamily,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
        )
    }
}
