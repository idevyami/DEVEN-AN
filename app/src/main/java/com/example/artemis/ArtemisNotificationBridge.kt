package com.example.artemis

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

/**
 * Play-compliant background control & sensitive-action approval notification bridge.
 * Lets the user Approve, Reject, or Stop an active Artemis phone mission from any external app
 * via standard Android notification actions — requiring ZERO overlay (SYSTEM_ALERT_WINDOW) permissions.
 */
object ArtemisNotificationBridge {

    const val CHANNEL_ID = "deven_artemis_agent_channel"
    const val NOTIFICATION_ID = 9410
    const val ACTION_OPEN_ARTEMIS = "com.example.action.ARTEMIS_OPEN"
    const val ACTION_APPROVE_STEP = "com.example.action.ARTEMIS_APPROVE_STEP"
    const val ACTION_REJECT_STEP = "com.example.action.ARTEMIS_REJECT_STEP"
    const val ACTION_STOP_MISSION = "com.example.action.ARTEMIS_STOP_MISSION"
    const val EXTRA_SESSION_ID = "extra_artemis_session_id"
    const val EXTRA_STEP_NUMBER = "extra_artemis_step_number"

    @Volatile
    var activeEngineRef: ArtemisAgentEngine? = null

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "DEVEN Artemis OS Agent",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Live progress, sensitive-action approvals, and emergency stop controls for Artemis"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showLiveProgressNotification(
        context: Context?,
        goal: String,
        stepNumber: Int,
        maxSteps: Int,
        statusText: String,
        isPersian: Boolean
    ) {
        val appContext = context?.applicationContext ?: return
        if (!canPostNotifications(appContext)) return
        ensureChannel(appContext)

        val openPi = PendingIntent.getActivity(
            appContext,
            9411,
            Intent(appContext, MainActivity::class.java).apply {
                action = ACTION_OPEN_ARTEMIS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPi = PendingIntent.getBroadcast(
            appContext,
            9412,
            Intent(appContext, ArtemisNotificationActionReceiver::class.java).apply {
                action = ACTION_STOP_MISSION
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPersian) {
            "آرتمیس فعال است (گام $stepNumber/$maxSteps)"
        } else {
            "Artemis Active (Step $stepNumber/$maxSteps)"
        }

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(statusText.ifBlank { goal }.take(160))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPi)
            .addAction(0, if (isPersian) "توقف فوری" else "Stop", stopPi)
            .addAction(0, if (isPersian) "باز کردن آرتمیس" else "Open", openPi)

        notifySafely(appContext, builder)
    }

    fun showSensitiveApprovalNotification(
        context: Context?,
        pending: ArtemisPendingApproval,
        isPersian: Boolean
    ) {
        val appContext = context?.applicationContext ?: return
        if (!canPostNotifications(appContext)) return
        ensureChannel(appContext)

        val openPi = PendingIntent.getActivity(
            appContext,
            9411,
            Intent(appContext, MainActivity::class.java).apply {
                action = ACTION_OPEN_ARTEMIS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val approvePi = PendingIntent.getBroadcast(
            appContext,
            9413,
            Intent(appContext, ArtemisNotificationActionReceiver::class.java).apply {
                action = ACTION_APPROVE_STEP
                putExtra(EXTRA_SESSION_ID, pending.sessionId)
                putExtra(EXTRA_STEP_NUMBER, pending.stepNumber)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rejectPi = PendingIntent.getBroadcast(
            appContext,
            9414,
            Intent(appContext, ArtemisNotificationActionReceiver::class.java).apply {
                action = ACTION_REJECT_STEP
                putExtra(EXTRA_SESSION_ID, pending.sessionId)
                putExtra(EXTRA_STEP_NUMBER, pending.stepNumber)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPi = PendingIntent.getBroadcast(
            appContext,
            9412,
            Intent(appContext, ArtemisNotificationActionReceiver::class.java).apply {
                action = ACTION_STOP_MISSION
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPersian) {
            "تأیید اقدام حساس آرتمیس • گام ${pending.stepNumber}"
        } else {
            "Artemis Sensitive Action Approval • Step ${pending.stepNumber}"
        }
        val body = if (isPersian) {
            "${pending.actionPlan.actionType.titleFa} (${pending.targetSummary}): ${pending.riskReasonFa}"
        } else {
            "${pending.actionPlan.actionType.titleEn} (${pending.targetSummary}): ${pending.riskReasonEn}"
        }

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body.take(180))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setContentIntent(openPi)
            .addAction(0, if (isPersian) "تأیید" else "Approve", approvePi)
            .addAction(0, if (isPersian) "رد" else "Reject", rejectPi)
            .addAction(0, if (isPersian) "توقف" else "Stop", stopPi)

        notifySafely(appContext, builder)
    }

    fun dismissNotification(context: Context?) {
        val appContext = context?.applicationContext ?: return
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
        }
    }

    private fun notifySafely(appContext: Context, builder: NotificationCompat.Builder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }
}

class ArtemisNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val engine = ArtemisNotificationBridge.activeEngineRef ?: return
        val sessionIdExtra = intent?.getStringExtra(ArtemisNotificationBridge.EXTRA_SESSION_ID)
        val stepNumberExtra = intent?.getIntExtra(ArtemisNotificationBridge.EXTRA_STEP_NUMBER, -1) ?: -1
        when (intent?.action) {
            ArtemisNotificationBridge.ACTION_APPROVE_STEP -> {
                engine.resolvePendingApproval(
                    decision = ArtemisApprovalDecision.APPROVE_ONCE,
                    expectedSessionId = sessionIdExtra,
                    expectedStepNumber = stepNumberExtra.takeIf { it > 0 }
                )
            }
            ArtemisNotificationBridge.ACTION_REJECT_STEP -> {
                engine.resolvePendingApproval(
                    decision = ArtemisApprovalDecision.REJECT_AND_REPLAN,
                    expectedSessionId = sessionIdExtra,
                    expectedStepNumber = stepNumberExtra.takeIf { it > 0 }
                )
            }
            ArtemisNotificationBridge.ACTION_STOP_MISSION -> {
                engine.stopMission()
                ArtemisNotificationBridge.dismissNotification(context)
            }
        }
    }
}
