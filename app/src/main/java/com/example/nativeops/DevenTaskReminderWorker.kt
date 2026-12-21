package com.example.nativeops

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.models.TaskReminderRepeat
import java.util.concurrent.TimeUnit

private const val REMINDER_TAG = "DevenTaskReminder"
private const val CHANNEL_ID = "deven_task_reminders"
private const val KEY_TASK_ID = "task_id"
private const val KEY_TASK_TITLE = "task_title"
private const val KEY_IS_PERSIAN = "is_persian"

/**
 * Play-Policy-compliant background task reminder worker using standard Android WorkManager
 * (no SCHEDULE_EXACT_ALARM, no persistent foreground service).
 */
class DevenTaskReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID).orEmpty()
        val taskTitle = inputData.getString(KEY_TASK_TITLE).orEmpty().ifBlank { "DEVEN Task" }
        val isPersian = inputData.getBoolean(KEY_IS_PERSIAN, true)

        return try {
            ensureNotificationChannel(applicationContext)
            val canNotify = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    applicationContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            if (canNotify) {
                val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("deven_open_task_id", taskId)
                }
                val pendingIntent = PendingIntent.getActivity(
                    applicationContext,
                    taskId.hashCode(),
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val title = if (isPersian) "یادآور وظیفه DEVEN" else "DEVEN Task Reminder"
                val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(taskTitle)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()
                runCatching {
                    NotificationManagerCompat.from(applicationContext)
                        .notify(taskId.hashCode(), notification)
                }.onFailure {
                    Log.w(REMINDER_TAG, "Notification dispatch skipped: ${it.message}")
                }
            }
            Result.success()
        } catch (e: Exception) {
            Log.e(REMINDER_TAG, "Task reminder worker failed", e)
            Result.failure()
        }
    }

    companion object {
        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "DEVEN Task Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Scheduled background reminders for project tasks"
                }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.createNotificationChannel(channel)
            }
        }
    }
}

object TaskReminderScheduler {

    fun uniqueWorkName(taskId: String): String = "deven_task_reminder_$taskId"

    fun scheduleReminder(
        context: Context,
        taskId: String,
        taskTitle: String,
        delayMinutes: Long,
        repeat: TaskReminderRepeat,
        isPersian: Boolean
    ): String {
        val safeDelay = delayMinutes.coerceAtLeast(1L)
        val workName = uniqueWorkName(taskId)
        val data = workDataOf(
            KEY_TASK_ID to taskId,
            KEY_TASK_TITLE to taskTitle,
            KEY_IS_PERSIAN to isPersian
        )

        var workRequestId = "wm_pending_$taskId"
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (repeat == TaskReminderRepeat.DAILY) {
                val req = PeriodicWorkRequestBuilder<DevenTaskReminderWorker>(24, TimeUnit.HOURS)
                    .setInitialDelay(safeDelay, TimeUnit.MINUTES)
                    .setInputData(data)
                    .addTag(REMINDER_TAG)
                    .build()
                workRequestId = req.id.toString()
                wm.enqueueUniquePeriodicWork(
                    workName,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req
                )
            } else {
                val req = OneTimeWorkRequestBuilder<DevenTaskReminderWorker>()
                    .setInitialDelay(safeDelay, TimeUnit.MINUTES)
                    .setInputData(data)
                    .addTag(REMINDER_TAG)
                    .build()
                workRequestId = req.id.toString()
                wm.enqueueUniqueWork(
                    workName,
                    ExistingWorkPolicy.REPLACE,
                    req
                )
            }
        }.onFailure {
            Log.w(REMINDER_TAG, "WorkManager schedule note (headless/test): ${it.message}")
        }
        return workRequestId
    }

    fun cancelReminder(context: Context, taskId: String) {
        val workName = uniqueWorkName(taskId)
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName)
        }.onFailure {
            Log.w(REMINDER_TAG, "WorkManager cancel note (headless/test): ${it.message}")
        }
    }
}
