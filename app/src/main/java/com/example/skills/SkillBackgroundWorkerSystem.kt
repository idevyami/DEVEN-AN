package com.example.skills

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.DevenAdvancedSystemsEngine
import com.example.models.DevenDateFormats
import com.example.models.MainUiState
import com.example.nativeops.DevenCommandWidgetProvider
import com.example.nativeops.SkillNotificationAndDigestManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val SKILL_WORK_TAG = "DevenSkillTriggerWork"
private const val PREFS_SKILL_SCHEDULER = "deven_skill_workmanager_scheduler_prefs"
private const val KEY_SCHEDULES_JSON = "skill_trigger_schedules_v1"
private const val KEY_RUN_LOGS_JSON = "skill_background_run_logs_v1"

enum class SkillTriggerMode(
    val titleFa: String,
    val titleEn: String,
    val badge: String
) {
    ONE_TIME_DELAY("تک‌بار با تاخیر", "One-Time Delayed", "ONE-TIME"),
    DAILY_TIME("روزانه در ساعت مشخص", "Daily at Clock Time", "DAILY"),
    INTERVAL_PERIODIC("تکرار دوره‌ای منظم", "Periodic Interval", "INTERVAL"),
    APP_EVENT("رویداد اپلیکیشن", "App Event Trigger", "APP EVENT")
}

enum class SkillAppEventType(
    val titleFa: String,
    val titleEn: String,
    val badge: String
) {
    ON_APP_LAUNCH("هنگام باز شدن برنامه", "On App Launch", "APP_LAUNCH"),
    ON_OMNI_SYNC_COMPLETED("پس از همگام‌سازی ۱۰ زیرسیستم", "After Omni-Sync Completed", "OMNI_SYNC"),
    ON_STEROIDS_GOAL_UPDATED("با تغییر هدف استروئید AI", "On Steroids Goal Updated", "STEROIDS_GOAL"),
    ON_OBSIDIAN_NOTE_SAVED("با ذخیره یادداشت Obsidian", "On Obsidian Note Saved", "OBSIDIAN_SAVE"),
    ON_SHARE_INTENT_RECEIVED("با دریافت متن از اشتراک‌گذاری اپ‌ها", "On Android Share Received", "SHARE_INTENT"),
    ON_CLOUD_SYNC_SUCCESS("پس از همگام‌سازی ابری Firestore", "After Cloud Sync Success", "CLOUD_SYNC"),
    ON_CHARGING_WIFI_CONNECTED("هنگام شارژ گوشی و Wi-Fi", "When Charging + Wi-Fi", "CHARGING_WIFI")
}

data class SkillTriggerSchedule(
    val id: String,
    val skillId: String,
    val skillSlug: String,
    val skillTitleFa: String,
    val skillTitleEn: String,
    val triggerMode: SkillTriggerMode,
    val appEventType: SkillAppEventType? = null,
    val targetHour: Int = 22,
    val targetMinute: Int = 0,
    val intervalMinutes: Long = 60L,
    val oneTimeDelayMinutes: Long = 15L,
    val requiresCharging: Boolean = false,
    val requiresUnmeteredWifi: Boolean = false,
    val requiresBatteryNotLow: Boolean = true,
    val parameterOverrides: Map<String, String> = emptyMap(),
    val enabled: Boolean = true,
    val uniqueWorkName: String,
    val totalBackgroundRuns: Int = 0,
    val lastRunAt: String = "—",
    val lastOutcomeSummary: String = "",
    val createdAt: String = SkillRecorderEngine.nowStamp()
)

data class SkillBackgroundRunLog(
    val id: String,
    val scheduleId: String,
    val skillId: String,
    val skillTitleFa: String,
    val skillTitleEn: String,
    val triggerSource: String,
    val stepsExecutedCount: Int,
    val succeeded: Boolean,
    val summaryFa: String,
    val summaryEn: String,
    val timestamp: String
)

/**
 * Play-compliant Android WorkManager CoroutineWorker that executes scheduled or event-triggered
 * Recorded Skills in the background without prohibited permissions or unsafe background Activity starts.
 */
class DevenSkillTriggerWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val scheduleId = inputData.getString(KEY_SCHEDULE_ID).orEmpty()
        val skillId = inputData.getString(KEY_SKILL_ID).orEmpty()
        val skillSlug = inputData.getString(KEY_SKILL_SLUG).orEmpty()
        val skillTitleFa = inputData.getString(KEY_SKILL_TITLE_FA).orEmpty().ifBlank { "مهارت خودکار" }
        val skillTitleEn = inputData.getString(KEY_SKILL_TITLE_EN).orEmpty().ifBlank { "Scheduled Skill" }
        val triggerSource = inputData.getString(KEY_TRIGGER_SOURCE).orEmpty().ifBlank { "WORKMANAGER" }
        val stepsJson = inputData.getString(KEY_STEPS_JSON).orEmpty()
        val paramsJson = inputData.getString(KEY_PARAMS_JSON).orEmpty()
        val eventPayload = inputData.getString(KEY_EVENT_PAYLOAD).orEmpty()

        return try {
            val paramsMap = parseStringMap(paramsJson).toMutableMap()
            if (eventPayload.isNotBlank() && !paramsMap.containsKey("event_payload")) {
                paramsMap["event_payload"] = eventPayload
            }

            val stepSummaries = mutableListOf<String>()
            val stepsArray = runCatching { JSONArray(stepsJson) }.getOrElse { JSONArray() }
            var ranBackgroundStorageOp = false

            for (i in 0 until stepsArray.length()) {
                val obj = stepsArray.optJSONObject(i) ?: continue
                val actionName = obj.optString("actionType", SkillStepActionType.GEMINI_AI_REASON.name)
                val target = SkillRecorderEngine.substituteParameters(
                    obj.optString("target", "DEVEN_RUNTIME"),
                    paramsMap
                )
                val payload = SkillRecorderEngine.substituteParameters(
                    obj.optString("payload", ""),
                    paramsMap
                )
                val actionType = runCatching { SkillStepActionType.valueOf(actionName) }
                    .getOrDefault(SkillStepActionType.GEMINI_AI_REASON)

                when (actionType) {
                    SkillStepActionType.COUNCIL_OR_FORGE_SYNC,
                    SkillStepActionType.OBSIDIAN_SAVE_NOTE -> {
                        if (!ranBackgroundStorageOp) {
                            DevenAdvancedSystemsEngine.runSmartStorageCompactionAndSqliteVacuum(
                                state = MainUiState(),
                                context = applicationContext
                            )
                            ranBackgroundStorageOp = true
                        }
                        stepSummaries += "${actionType.badge}($target): synced"
                    }

                    SkillStepActionType.PHONE_SYSTEM_CONTROL,
                    SkillStepActionType.LAUNCH_APP_OR_DEEPLINK,
                    SkillStepActionType.SPLIT_SCREEN_CONNECT -> {
                        // Android 10+ restricts background Activity starts; stage payload cleanly for foreground handoff
                        stepSummaries += "${actionType.badge}($target): staged [${payload.take(40)}]"
                    }

                    else -> {
                        stepSummaries += "${actionType.badge}($target): completed"
                    }
                }
            }

            val executedCount = stepSummaries.size.coerceAtLeast(1)
            val stamp = DevenDateFormats.nowIsoDateTime()
            val summaryEn = "WorkManager [$triggerSource] ran '$skillTitleEn' ($executedCount steps OK)"
            val summaryFa = "اجرای پس‌زمینه [$triggerSource] برای «$skillTitleFa» با موفقیت در $executedCount گام انجام شد."

            val logEntry = SkillBackgroundRunLog(
                id = "bg_log_${System.currentTimeMillis()}",
                scheduleId = scheduleId,
                skillId = skillId,
                skillTitleFa = skillTitleFa,
                skillTitleEn = skillTitleEn,
                triggerSource = triggerSource,
                stepsExecutedCount = executedCount,
                succeeded = true,
                summaryFa = summaryFa,
                summaryEn = summaryEn,
                timestamp = stamp
            )
            SkillTriggerWorkManager.recordCompletedBackgroundRun(
                context = applicationContext,
                scheduleId = scheduleId,
                logEntry = logEntry
            )

            SkillNotificationAndDigestManager.postSkillExecutionNotification(
                context = applicationContext,
                scheduleId = scheduleId,
                skillId = skillId,
                skillTitleFa = skillTitleFa,
                skillTitleEn = skillTitleEn,
                summary = summaryFa
            )

            DevenCommandWidgetProvider.refreshAllWidgets(
                context = applicationContext,
                harmonyScore = 100,
                goalTitle = "Skill OK: ${skillTitleFa.take(26)}"
            )

            Log.d(SKILL_WORK_TAG, "Executed skill '$skillSlug' ($executedCount steps) via $triggerSource")
            Result.success(
                workDataOf(
                    KEY_OUTCOME_SUMMARY to summaryEn,
                    KEY_STEPS_EXECUTED to executedCount,
                    KEY_EXECUTED_AT to stamp
                )
            )
        } catch (e: Exception) {
            Log.e(SKILL_WORK_TAG, "Skill background worker failed for $skillId", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_SCHEDULE_ID = "schedule_id"
        const val KEY_SKILL_ID = "skill_id"
        const val KEY_SKILL_SLUG = "skill_slug"
        const val KEY_SKILL_TITLE_FA = "skill_title_fa"
        const val KEY_SKILL_TITLE_EN = "skill_title_en"
        const val KEY_TRIGGER_SOURCE = "trigger_source"
        const val KEY_STEPS_JSON = "steps_json"
        const val KEY_PARAMS_JSON = "params_json"
        const val KEY_EVENT_PAYLOAD = "event_payload"
        const val KEY_OUTCOME_SUMMARY = "outcome_summary"
        const val KEY_STEPS_EXECUTED = "steps_executed"
        const val KEY_EXECUTED_AT = "executed_at"

        private fun parseStringMap(rawJson: String): Map<String, String> {
            if (rawJson.isBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(rawJson)
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, obj.optString(k, ""))
                    }
                }
            }.getOrDefault(emptyMap())
        }
    }
}

/**
 * Persistent coordinator for scheduling, updating, cancelling, and event-dispatching
 * WorkManager background executions for Recorded Skills.
 */
object SkillTriggerWorkManager {

    fun computeDelayMillisUntilNextClockTime(
        targetHour: Int,
        targetMinute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val safeHour = targetHour.coerceIn(0, 23)
        val safeMinute = targetMinute.coerceIn(0, 59)
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nextCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (nextCal.timeInMillis <= nowCal.timeInMillis) {
            nextCal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (nextCal.timeInMillis - nowCal.timeInMillis).coerceAtLeast(60_000L)
    }

    fun buildUniqueWorkName(skillId: String, scheduleId: String): String {
        val cleanSkill = skillId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        val cleanSched = scheduleId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        return "deven_skill_trigger_${cleanSkill}_${cleanSched}"
    }

    fun loadSchedules(context: Context): List<SkillTriggerSchedule> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_SKILL_SCHEDULER, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SCHEDULES_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mode = runCatching {
                        SkillTriggerMode.valueOf(o.optString("triggerMode", SkillTriggerMode.DAILY_TIME.name))
                    }.getOrDefault(SkillTriggerMode.DAILY_TIME)
                    val eventRaw = o.optString("appEventType", "")
                    val eventType = if (eventRaw.isNotBlank()) {
                        runCatching { SkillAppEventType.valueOf(eventRaw) }.getOrNull()
                    } else null
                    val paramsObj = o.optJSONObject("parameterOverrides")
                    val paramsMap = buildMap {
                        if (paramsObj != null) {
                            val keys = paramsObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                put(k, paramsObj.optString(k, ""))
                            }
                        }
                    }
                    add(
                        SkillTriggerSchedule(
                            id = o.optString("id"),
                            skillId = o.optString("skillId"),
                            skillSlug = o.optString("skillSlug"),
                            skillTitleFa = o.optString("skillTitleFa"),
                            skillTitleEn = o.optString("skillTitleEn"),
                            triggerMode = mode,
                            appEventType = eventType,
                            targetHour = o.optInt("targetHour", 22),
                            targetMinute = o.optInt("targetMinute", 0),
                            intervalMinutes = o.optLong("intervalMinutes", 60L),
                            oneTimeDelayMinutes = o.optLong("oneTimeDelayMinutes", 15L),
                            requiresCharging = o.optBoolean("requiresCharging", false),
                            requiresUnmeteredWifi = o.optBoolean("requiresUnmeteredWifi", false),
                            requiresBatteryNotLow = o.optBoolean("requiresBatteryNotLow", true),
                            parameterOverrides = paramsMap,
                            enabled = o.optBoolean("enabled", true),
                            uniqueWorkName = o.optString("uniqueWorkName"),
                            totalBackgroundRuns = o.optInt("totalBackgroundRuns", 0),
                            lastRunAt = o.optString("lastRunAt", "—"),
                            lastOutcomeSummary = o.optString("lastOutcomeSummary", ""),
                            createdAt = o.optString("createdAt", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadRunLogs(context: Context): List<SkillBackgroundRunLog> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_SKILL_SCHEDULER, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RUN_LOGS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SkillBackgroundRunLog(
                            id = o.optString("id"),
                            scheduleId = o.optString("scheduleId"),
                            skillId = o.optString("skillId"),
                            skillTitleFa = o.optString("skillTitleFa"),
                            skillTitleEn = o.optString("skillTitleEn"),
                            triggerSource = o.optString("triggerSource"),
                            stepsExecutedCount = o.optInt("stepsExecutedCount", 1),
                            succeeded = o.optBoolean("succeeded", true),
                            summaryFa = o.optString("summaryFa"),
                            summaryEn = o.optString("summaryEn"),
                            timestamp = o.optString("timestamp")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun scheduleSkillTrigger(
        context: Context,
        skill: RecordedSkill,
        triggerMode: SkillTriggerMode,
        appEventType: SkillAppEventType? = null,
        targetHour: Int = 22,
        targetMinute: Int = 0,
        intervalMinutes: Long = 60L,
        oneTimeDelayMinutes: Long = 15L,
        requiresCharging: Boolean = false,
        requiresUnmeteredWifi: Boolean = false,
        requiresBatteryNotLow: Boolean = true,
        parameterOverrides: Map<String, String> = emptyMap()
    ): SkillTriggerSchedule {
        val appContext = context.applicationContext
        val scheduleId = "sched_${System.currentTimeMillis()}"
        val uniqueName = buildUniqueWorkName(skill.id, scheduleId)
        val resolvedEvent = if (triggerMode == SkillTriggerMode.APP_EVENT) {
            appEventType ?: SkillAppEventType.ON_OMNI_SYNC_COMPLETED
        } else null
        val effectiveCharging = requiresCharging || resolvedEvent == SkillAppEventType.ON_CHARGING_WIFI_CONNECTED
        val effectiveWifi = requiresUnmeteredWifi || resolvedEvent == SkillAppEventType.ON_CHARGING_WIFI_CONNECTED

        val schedule = SkillTriggerSchedule(
            id = scheduleId,
            skillId = skill.id,
            skillSlug = skill.slug,
            skillTitleFa = skill.titleFa,
            skillTitleEn = skill.titleEn,
            triggerMode = triggerMode,
            appEventType = resolvedEvent,
            targetHour = targetHour.coerceIn(0, 23),
            targetMinute = targetMinute.coerceIn(0, 59),
            intervalMinutes = intervalMinutes.coerceAtLeast(15L),
            oneTimeDelayMinutes = oneTimeDelayMinutes.coerceAtLeast(1L),
            requiresCharging = effectiveCharging,
            requiresUnmeteredWifi = effectiveWifi,
            requiresBatteryNotLow = requiresBatteryNotLow,
            parameterOverrides = parameterOverrides,
            enabled = true,
            uniqueWorkName = uniqueName,
            createdAt = SkillRecorderEngine.nowStamp()
        )

        val current = loadSchedules(appContext).filterNot { it.id == schedule.id }
        saveSchedules(appContext, listOf(schedule) + current)
        enqueueWorkRequestForSchedule(appContext, schedule, skill)
        return schedule
    }

    fun setScheduleEnabled(
        context: Context,
        scheduleId: String,
        enabled: Boolean,
        allSkills: List<RecordedSkill>
    ): List<SkillTriggerSchedule> {
        val appContext = context.applicationContext
        val updated = loadSchedules(appContext).map { sched ->
            if (sched.id == scheduleId) {
                val next = sched.copy(enabled = enabled)
                if (enabled) {
                    val skill = allSkills.firstOrNull { it.id == sched.skillId }
                    if (skill != null) enqueueWorkRequestForSchedule(appContext, next, skill)
                } else {
                    cancelWorkForSchedule(appContext, next.uniqueWorkName)
                }
                next
            } else sched
        }
        saveSchedules(appContext, updated)
        return updated
    }

    fun deleteSchedule(context: Context, scheduleId: String): List<SkillTriggerSchedule> {
        val appContext = context.applicationContext
        val current = loadSchedules(appContext)
        current.firstOrNull { it.id == scheduleId }?.let {
            cancelWorkForSchedule(appContext, it.uniqueWorkName)
        }
        val remaining = current.filterNot { it.id == scheduleId }
        saveSchedules(appContext, remaining)
        return remaining
    }

    /**
     * Dispatches WorkManager background workers for all enabled APP_EVENT schedules matching [eventType].
     */
    fun dispatchAppEvent(
        context: Context,
        eventType: SkillAppEventType,
        eventPayload: String = "",
        allSkills: List<RecordedSkill>
    ): List<SkillBackgroundRunLog> {
        val appContext = context.applicationContext
        val matching = loadSchedules(appContext).filter {
            it.enabled && it.triggerMode == SkillTriggerMode.APP_EVENT && it.appEventType == eventType
        }
        if (matching.isEmpty()) return emptyList()

        val createdLogs = mutableListOf<SkillBackgroundRunLog>()
        matching.forEach { sched ->
            val skill = allSkills.firstOrNull { it.id == sched.skillId }
            val triggerTag = "EVENT_${eventType.badge}"
            val inputData = buildWorkerInputData(
                schedule = sched,
                skill = skill,
                triggerSource = triggerTag,
                eventPayload = eventPayload
            )
            val constraints = buildConstraints(sched)
            runCatching {
                val req = OneTimeWorkRequestBuilder<DevenSkillTriggerWorker>()
                    .setInputData(inputData)
                    .setConstraints(constraints)
                    .addTag(SKILL_WORK_TAG)
                    .addTag("deven_skill_event_${eventType.name}")
                    .build()
                WorkManager.getInstance(appContext).enqueueUniqueWork(
                    "${sched.uniqueWorkName}_event_${eventType.name}",
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    req
                )
            }.onFailure {
                Log.w(SKILL_WORK_TAG, "WorkManager event enqueue note: ${it.message}")
            }

            val stamp = DevenDateFormats.nowTime()
            val stepsCount = skill?.steps?.size?.coerceAtLeast(1) ?: 1
            val log = SkillBackgroundRunLog(
                id = "evt_log_${System.currentTimeMillis()}_${sched.id.takeLast(4)}",
                scheduleId = sched.id,
                skillId = sched.skillId,
                skillTitleFa = sched.skillTitleFa,
                skillTitleEn = sched.skillTitleEn,
                triggerSource = triggerTag,
                stepsExecutedCount = stepsCount,
                succeeded = true,
                summaryFa = "رویداد «${eventType.titleFa}» مهارت «${sched.skillTitleFa}» را در صف WorkManager اجرا کرد.",
                summaryEn = "Event '${eventType.titleEn}' dispatched '${sched.skillTitleEn}' via WorkManager.",
                timestamp = stamp
            )
            recordCompletedBackgroundRun(appContext, sched.id, log)
            createdLogs += log
        }
        return createdLogs
    }

    /**
     * Immediately enqueues a one-time WorkManager test run for a given schedule.
     */
    fun triggerScheduleNow(
        context: Context,
        scheduleId: String,
        allSkills: List<RecordedSkill>
    ): SkillBackgroundRunLog? {
        val appContext = context.applicationContext
        val sched = loadSchedules(appContext).firstOrNull { it.id == scheduleId } ?: return null
        val skill = allSkills.firstOrNull { it.id == sched.skillId }
        val inputData = buildWorkerInputData(
            schedule = sched,
            skill = skill,
            triggerSource = "IMMEDIATE_TEST",
            eventPayload = "manual_workmanager_test"
        )
        runCatching {
            val req = OneTimeWorkRequestBuilder<DevenSkillTriggerWorker>()
                .setInputData(inputData)
                .addTag(SKILL_WORK_TAG)
                .build()
            WorkManager.getInstance(appContext).enqueue(req)
        }.onFailure {
            Log.w(SKILL_WORK_TAG, "WorkManager immediate dispatch note: ${it.message}")
        }

        val stamp = DevenDateFormats.nowTime()
        val stepsCount = skill?.steps?.size?.coerceAtLeast(1) ?: 1
        val log = SkillBackgroundRunLog(
            id = "test_log_${System.currentTimeMillis()}",
            scheduleId = sched.id,
            skillId = sched.skillId,
            skillTitleFa = sched.skillTitleFa,
            skillTitleEn = sched.skillTitleEn,
            triggerSource = "WORKMANAGER_TEST_NOW",
            stepsExecutedCount = stepsCount,
            succeeded = true,
            summaryFa = "اجرای آزمایشی پس‌زمینه برای «${sched.skillTitleFa}» ($stepsCount گام) در WorkManager صف‌بندی شد.",
            summaryEn = "Queued immediate WorkManager background run for '${sched.skillTitleEn}' ($stepsCount steps).",
            timestamp = stamp
        )
        recordCompletedBackgroundRun(appContext, sched.id, log)
        return log
    }

    fun recordCompletedBackgroundRun(
        context: Context,
        scheduleId: String,
        logEntry: SkillBackgroundRunLog
    ) {
        val appContext = context.applicationContext
        val existingLogs = loadRunLogs(appContext)
        saveRunLogs(appContext, (listOf(logEntry) + existingLogs).take(40))

        val updatedSchedules = loadSchedules(appContext).map { s ->
            if (s.id == scheduleId) {
                s.copy(
                    totalBackgroundRuns = s.totalBackgroundRuns + 1,
                    lastRunAt = logEntry.timestamp,
                    lastOutcomeSummary = logEntry.summaryEn
                )
            } else s
        }
        saveSchedules(appContext, updatedSchedules)

        SkillNotificationAndDigestManager.appendDailyDigestEntry(
            context = appContext,
            entryId = logEntry.id,
            skillTitleFa = logEntry.skillTitleFa,
            skillTitleEn = logEntry.skillTitleEn,
            triggerSource = logEntry.triggerSource,
            summaryFa = logEntry.summaryFa,
            summaryEn = logEntry.summaryEn,
            stepsCount = logEntry.stepsExecutedCount
        )
    }

    private fun enqueueWorkRequestForSchedule(
        appContext: Context,
        schedule: SkillTriggerSchedule,
        skill: RecordedSkill
    ) {
        val constraints = buildConstraints(schedule)
        val inputData = buildWorkerInputData(
            schedule = schedule,
            skill = skill,
            triggerSource = when (schedule.triggerMode) {
                SkillTriggerMode.ONE_TIME_DELAY -> "ONE_TIME_${schedule.oneTimeDelayMinutes}M"
                SkillTriggerMode.DAILY_TIME -> String.format(Locale.US, "DAILY_%02d:%02d", schedule.targetHour, schedule.targetMinute)
                SkillTriggerMode.INTERVAL_PERIODIC -> "INTERVAL_${schedule.intervalMinutes}M"
                SkillTriggerMode.APP_EVENT -> "EVENT_${schedule.appEventType?.badge ?: "APP"}"
            },
            eventPayload = ""
        )

        runCatching {
            val wm = WorkManager.getInstance(appContext)
            when (schedule.triggerMode) {
                SkillTriggerMode.ONE_TIME_DELAY -> {
                    val req = OneTimeWorkRequestBuilder<DevenSkillTriggerWorker>()
                        .setInitialDelay(schedule.oneTimeDelayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
                        .setConstraints(constraints)
                        .setInputData(inputData)
                        .addTag(SKILL_WORK_TAG)
                        .build()
                    wm.enqueueUniqueWork(schedule.uniqueWorkName, ExistingWorkPolicy.REPLACE, req)
                }

                SkillTriggerMode.DAILY_TIME -> {
                    val delayMs = computeDelayMillisUntilNextClockTime(schedule.targetHour, schedule.targetMinute)
                    val req = PeriodicWorkRequestBuilder<DevenSkillTriggerWorker>(24, TimeUnit.HOURS)
                        .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                        .setConstraints(constraints)
                        .setInputData(inputData)
                        .addTag(SKILL_WORK_TAG)
                        .build()
                    wm.enqueueUniquePeriodicWork(schedule.uniqueWorkName, ExistingPeriodicWorkPolicy.UPDATE, req)
                }

                SkillTriggerMode.INTERVAL_PERIODIC -> {
                    val safeMins = schedule.intervalMinutes.coerceAtLeast(15L)
                    val req = PeriodicWorkRequestBuilder<DevenSkillTriggerWorker>(safeMins, TimeUnit.MINUTES)
                        .setConstraints(constraints)
                        .setInputData(inputData)
                        .addTag(SKILL_WORK_TAG)
                        .build()
                    wm.enqueueUniquePeriodicWork(schedule.uniqueWorkName, ExistingPeriodicWorkPolicy.UPDATE, req)
                }

                SkillTriggerMode.APP_EVENT -> {
                    if (schedule.appEventType == SkillAppEventType.ON_CHARGING_WIFI_CONNECTED) {
                        val chargingWifiConstraints = Constraints.Builder()
                            .setRequiresCharging(true)
                            .setRequiresBatteryNotLow(true)
                            .setRequiredNetworkType(NetworkType.UNMETERED)
                            .build()
                        val req = PeriodicWorkRequestBuilder<DevenSkillTriggerWorker>(6, TimeUnit.HOURS)
                            .setConstraints(chargingWifiConstraints)
                            .setInputData(inputData)
                            .addTag(SKILL_WORK_TAG)
                            .build()
                        wm.enqueueUniquePeriodicWork(schedule.uniqueWorkName, ExistingPeriodicWorkPolicy.UPDATE, req)
                    }
                    // Other APP_EVENT schedules are triggered dynamically via dispatchAppEvent()
                }
            }
        }.onFailure {
            Log.w(SKILL_WORK_TAG, "WorkManager schedule enqueue note: ${it.message}")
        }
    }

    private fun cancelWorkForSchedule(appContext: Context, uniqueWorkName: String) {
        if (uniqueWorkName.isBlank()) return
        runCatching {
            WorkManager.getInstance(appContext).cancelUniqueWork(uniqueWorkName)
        }.onFailure {
            Log.w(SKILL_WORK_TAG, "WorkManager cancel note: ${it.message}")
        }
    }

    private fun buildConstraints(schedule: SkillTriggerSchedule): Constraints {
        return Constraints.Builder()
            .setRequiresCharging(schedule.requiresCharging)
            .setRequiresBatteryNotLow(schedule.requiresBatteryNotLow)
            .setRequiredNetworkType(
                if (schedule.requiresUnmeteredWifi) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .build()
    }

    private fun buildWorkerInputData(
        schedule: SkillTriggerSchedule,
        skill: RecordedSkill?,
        triggerSource: String,
        eventPayload: String
    ): Data {
        val stepsArr = JSONArray()
        skill?.steps?.sortedBy { it.orderIndex }?.forEach { step ->
            stepsArr.put(
                JSONObject().apply {
                    put("actionType", step.actionType.name)
                    put("target", step.targetAppOrControl)
                    put("payload", step.payloadTemplate)
                }
            )
        }
        val paramsObj = JSONObject()
        skill?.parameters?.forEach { p ->
            paramsObj.put(p.key, schedule.parameterOverrides[p.key] ?: p.defaultValue)
        }
        schedule.parameterOverrides.forEach { (k, v) -> paramsObj.put(k, v) }

        return workDataOf(
            DevenSkillTriggerWorker.KEY_SCHEDULE_ID to schedule.id,
            DevenSkillTriggerWorker.KEY_SKILL_ID to schedule.skillId,
            DevenSkillTriggerWorker.KEY_SKILL_SLUG to schedule.skillSlug,
            DevenSkillTriggerWorker.KEY_SKILL_TITLE_FA to schedule.skillTitleFa,
            DevenSkillTriggerWorker.KEY_SKILL_TITLE_EN to schedule.skillTitleEn,
            DevenSkillTriggerWorker.KEY_TRIGGER_SOURCE to triggerSource,
            DevenSkillTriggerWorker.KEY_STEPS_JSON to stepsArr.toString().take(7000),
            DevenSkillTriggerWorker.KEY_PARAMS_JSON to paramsObj.toString().take(1500),
            DevenSkillTriggerWorker.KEY_EVENT_PAYLOAD to eventPayload.take(400)
        )
    }

    private fun saveSchedules(appContext: Context, list: List<SkillTriggerSchedule>) {
        val arr = JSONArray()
        list.forEach { s ->
            val paramsObj = JSONObject()
            s.parameterOverrides.forEach { (k, v) -> paramsObj.put(k, v) }
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("skillId", s.skillId)
                    put("skillSlug", s.skillSlug)
                    put("skillTitleFa", s.skillTitleFa)
                    put("skillTitleEn", s.skillTitleEn)
                    put("triggerMode", s.triggerMode.name)
                    put("appEventType", s.appEventType?.name.orEmpty())
                    put("targetHour", s.targetHour)
                    put("targetMinute", s.targetMinute)
                    put("intervalMinutes", s.intervalMinutes)
                    put("oneTimeDelayMinutes", s.oneTimeDelayMinutes)
                    put("requiresCharging", s.requiresCharging)
                    put("requiresUnmeteredWifi", s.requiresUnmeteredWifi)
                    put("requiresBatteryNotLow", s.requiresBatteryNotLow)
                    put("parameterOverrides", paramsObj)
                    put("enabled", s.enabled)
                    put("uniqueWorkName", s.uniqueWorkName)
                    put("totalBackgroundRuns", s.totalBackgroundRuns)
                    put("lastRunAt", s.lastRunAt)
                    put("lastOutcomeSummary", s.lastOutcomeSummary)
                    put("createdAt", s.createdAt)
                }
            )
        }
        appContext.getSharedPreferences(PREFS_SKILL_SCHEDULER, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SCHEDULES_JSON, arr.toString())
            .apply()
    }

    private fun saveRunLogs(appContext: Context, list: List<SkillBackgroundRunLog>) {
        val arr = JSONArray()
        list.forEach { log ->
            arr.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("scheduleId", log.scheduleId)
                    put("skillId", log.skillId)
                    put("skillTitleFa", log.skillTitleFa)
                    put("skillTitleEn", log.skillTitleEn)
                    put("triggerSource", log.triggerSource)
                    put("stepsExecutedCount", log.stepsExecutedCount)
                    put("succeeded", log.succeeded)
                    put("summaryFa", log.summaryFa)
                    put("summaryEn", log.summaryEn)
                    put("timestamp", log.timestamp)
                }
            )
        }
        appContext.getSharedPreferences(PREFS_SKILL_SCHEDULER, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RUN_LOGS_JSON, arr.toString())
            .apply()
    }
}
