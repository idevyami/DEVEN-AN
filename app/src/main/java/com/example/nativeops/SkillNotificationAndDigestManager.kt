package com.example.nativeops

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.models.DevenDateFormats
import com.example.models.ObsidianVaultNote
import com.example.skills.SkillTriggerWorkManager
import org.json.JSONArray
import java.io.File

/**
 * Dual reporting coordinator for WorkManager background Skill runs:
 * 1) Interactive Android notifications with Run Again, Open Studio, and Pause Schedule actions.
 * 2) Persistent Obsidian Daily Digest markdown notes under 03_Daily_Skill_Digests/DEVEN-Digest-YYYY-MM-DD.md.
 */
object SkillNotificationAndDigestManager {

    const val CHANNEL_ID = "deven_skill_worker_channel"
    const val ACTION_OPEN_SKILL_STUDIO = "com.example.action.OPEN_SKILL_STUDIO"
    const val ACTION_SKILL_NOTIF_RUN_AGAIN = "com.example.action.SKILL_NOTIF_RUN_AGAIN"
    const val ACTION_SKILL_NOTIF_PAUSE_SCHEDULE = "com.example.action.SKILL_NOTIF_PAUSE_SCHEDULE"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_SKILL_ID = "extra_skill_id"

    private const val PREFS_DIGEST = "deven_skill_daily_digest_prefs"
    private const val KEY_RECORDED_ENTRY_IDS = "recorded_digest_entry_ids"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "DEVEN Background Skill Triggers",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Interactive execution reports and controls for scheduled DEVEN SKILL.md automations"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postSkillExecutionNotification(
        context: Context,
        scheduleId: String,
        skillId: String,
        skillTitleFa: String,
        skillTitleEn: String,
        summary: String,
        isPersian: Boolean = true
    ) {
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return
        ensureNotificationChannel(appContext)

        val openStudioIntent = Intent(appContext, MainActivity::class.java).apply {
            action = ACTION_OPEN_SKILL_STUDIO
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openStudioPi = PendingIntent.getActivity(
            appContext,
            ("open_${scheduleId}_${skillId}").hashCode(),
            openStudioIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val runAgainIntent = Intent(appContext, DevenSkillNotificationReceiver::class.java).apply {
            action = ACTION_SKILL_NOTIF_RUN_AGAIN
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(EXTRA_SKILL_ID, skillId)
        }
        val runAgainPi = PendingIntent.getBroadcast(
            appContext,
            ("run_${scheduleId}_${skillId}").hashCode(),
            runAgainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(appContext, DevenSkillNotificationReceiver::class.java).apply {
            action = ACTION_SKILL_NOTIF_PAUSE_SCHEDULE
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        val pausePi = PendingIntent.getBroadcast(
            appContext,
            ("pause_$scheduleId").hashCode(),
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titleText = if (isPersian) {
            "اجرای پس‌زمینه مهارت: ${skillTitleFa.take(44)}"
        } else {
            "Background Skill Completed: ${skillTitleEn.take(44)}"
        }

        runCatching {
            val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(titleText)
                .setContentText(summary.take(180))
                .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openStudioPi)
                .addAction(
                    0,
                    if (isPersian) "اجرای مجدد" else "Run Again",
                    runAgainPi
                )
                .addAction(
                    0,
                    if (isPersian) "استودیو مهارت" else "Open Studio",
                    openStudioPi
                )

            if (scheduleId.isNotBlank()) {
                builder.addAction(
                    0,
                    if (isPersian) "توقف زمان‌بند" else "Pause",
                    pausePi
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return@runCatching
            }
            try {
                NotificationManagerCompat.from(appContext)
                    .notify(("skill_notif_${scheduleId.ifBlank { skillId }}").hashCode(), builder.build())
            } catch (_: SecurityException) {
                // Notification permission revoked at runtime
            }
        }
    }

    fun todayDateKey(): String = DevenDateFormats.todayDayKey()

    fun todayDigestTitle(): String = "DEVEN-Digest-${todayDateKey()}"

    fun appendDailyDigestEntry(
        context: Context,
        entryId: String,
        skillTitleFa: String,
        skillTitleEn: String,
        triggerSource: String,
        summaryFa: String,
        summaryEn: String,
        stepsCount: Int
    ): ObsidianVaultNote {
        val appContext = context.applicationContext
        val dateKey = todayDateKey()
        val timeStamp = DevenDateFormats.nowTime()
        val prefs = appContext.getSharedPreferences(PREFS_DIGEST, Context.MODE_PRIVATE)
        val seenJson = prefs.getString(KEY_RECORDED_ENTRY_IDS, null).orEmpty()
        val seenList = runCatching {
            val arr = JSONArray(seenJson)
            MutableList(arr.length()) { arr.optString(it) }
        }.getOrElse { mutableListOf() }

        val digestKey = "digest_md_$dateKey"
        val header = buildString {
            appendLine("# Daily Automated Skill Digest — $dateKey")
            appendLine()
            appendLine("> Automated background & WorkManager execution report synced with [[DEVEN-Core-Architecture]] and [[Recorded-Skills-Index]].")
            appendLine()
            appendLine("| Time | Trigger Source | Skill | Steps | Outcome |")
            appendLine("|------|---------------|-------|-------|---------|")
        }

        val currentBody = prefs.getString(digestKey, null)?.takeIf { it.isNotBlank() } ?: header
        val updatedBody = if (entryId.isNotBlank() && entryId in seenList) {
            currentBody
        } else {
            if (entryId.isNotBlank()) {
                seenList.add(0, entryId)
                val trimmed = JSONArray(seenList.take(80)).toString()
                prefs.edit().putString(KEY_RECORDED_ENTRY_IDS, trimmed).apply()
            }
            val safeEn = skillTitleEn.replace("|", "/")
            val safeFa = skillTitleFa.replace("|", "/")
            val safeSummary = summaryEn.ifBlank { summaryFa }.replace("|", "/")
            val row = "| $timeStamp | `$triggerSource` | **$safeEn** ($safeFa) | $stepsCount | $safeSummary |"
            "$currentBody\n$row\n".also { nextText ->
                prefs.edit().putString(digestKey, nextText).apply()
                writeDigestFile(appContext, dateKey, nextText)
            }
        }

        return buildObsidianNoteForDigest(dateKey, updatedBody, timeStamp)
    }

    fun loadTodayDigestNoteIfExists(context: Context): ObsidianVaultNote? {
        val appContext = context.applicationContext
        val dateKey = todayDateKey()
        val prefs = appContext.getSharedPreferences(PREFS_DIGEST, Context.MODE_PRIVATE)
        val existing = prefs.getString("digest_md_$dateKey", null)
        if (existing.isNullOrBlank()) return null
        val stamp = DevenDateFormats.nowTime()
        return buildObsidianNoteForDigest(dateKey, existing, stamp)
    }

    private fun buildObsidianNoteForDigest(
        dateKey: String,
        body: String,
        updatedStamp: String
    ): ObsidianVaultNote {
        return ObsidianVaultNote(
            id = "obs_daily_digest_$dateKey",
            title = "DEVEN-Digest-$dateKey",
            folder = "03_Daily_Skill_Digests",
            yamlFrontmatter = "---\ntype: daily-skill-digest\ndate: $dateKey\nupdated_at: $updatedStamp\n---",
            markdownBody = body,
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[Recorded-Skills-Index]]"),
            tags = listOf("#deven/daily-digest", "#workmanager", "#skill-md"),
            syncTier = "TIER-1 WORKER + OBSIDIAN",
            updatedAt = updatedStamp
        )
    }

    private fun writeDigestFile(context: Context, dateKey: String, content: String) {
        runCatching {
            val dir = File(context.filesDir, "obsidian_vault/03_Daily_Skill_Digests")
            if (!dir.exists()) dir.mkdirs()
            File(dir, "DEVEN-Digest-$dateKey.md").writeText(content)
        }
    }
}

class DevenSkillNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getStringExtra(SkillNotificationAndDigestManager.EXTRA_SCHEDULE_ID).orEmpty()
        when (intent.action) {
            SkillNotificationAndDigestManager.ACTION_SKILL_NOTIF_RUN_AGAIN -> {
                if (scheduleId.isNotBlank()) {
                    SkillTriggerWorkManager.triggerScheduleNow(
                        context = context.applicationContext,
                        scheduleId = scheduleId,
                        allSkills = emptyList()
                    )
                }
            }

            SkillNotificationAndDigestManager.ACTION_SKILL_NOTIF_PAUSE_SCHEDULE -> {
                if (scheduleId.isNotBlank()) {
                    SkillTriggerWorkManager.setScheduleEnabled(
                        context = context.applicationContext,
                        scheduleId = scheduleId,
                        enabled = false,
                        allSkills = emptyList()
                    )
                    runCatching {
                        NotificationManagerCompat.from(context.applicationContext)
                            .cancel(("skill_notif_$scheduleId").hashCode())
                    }
                }
            }
        }
    }
}
