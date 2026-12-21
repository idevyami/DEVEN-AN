package com.example.nativeops

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Native Android Home Screen Command Widget displaying live 10/10 Harmony Score,
 * active Steroids Master Goal, and one-tap deep-links for Omni-Sync, Voice Copilot,
 * and Emergency Kill-Switch.
 */
class DevenCommandWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val score = prefs.getInt(KEY_HARMONY_SCORE, 100)
        val goal = prefs.getString(KEY_ACTIVE_GOAL, "10/10 Omni-Sync Ready") ?: "10/10 Omni-Sync Ready"
        appWidgetIds.forEach { widgetId ->
            updateSingleWidget(context, appWidgetManager, widgetId, score, goal)
        }
    }

    companion object {
        const val ACTION_QUICK_OMNI_SYNC = "com.example.action.QUICK_OMNI_SYNC"
        const val ACTION_VOICE_COPILOT = "com.example.action.VOICE_COPILOT"
        const val ACTION_EMERGENCY_KILL = "com.example.action.EMERGENCY_KILL"
        const val ACTION_RECORD_SKILL = "com.example.action.RECORD_SKILL"
        const val ACTION_RUN_PINNED_SKILL = "com.example.action.RUN_PINNED_SKILL"
        const val ACTION_QUICK_CAPTURE_NOTE = "com.example.action.QUICK_CAPTURE_NOTE"
        const val ACTION_QUICK_CAPTURE_TASK = "com.example.action.QUICK_CAPTURE_TASK"

        private const val WIDGET_PREFS = "deven_widget_state"
        private const val KEY_HARMONY_SCORE = "harmony_score"
        private const val KEY_ACTIVE_GOAL = "active_goal"

        fun refreshAllWidgets(context: Context, harmonyScore: Int, goalTitle: String) {
            val appContext = context.applicationContext
            appContext.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_HARMONY_SCORE, harmonyScore)
                .putString(KEY_ACTIVE_GOAL, goalTitle.take(64))
                .apply()

            runCatching {
                val manager = AppWidgetManager.getInstance(appContext)
                val component = ComponentName(appContext, DevenCommandWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                ids.forEach { id ->
                    updateSingleWidget(appContext, manager, id, harmonyScore, goalTitle)
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed refreshing DEVEN home widgets", err)
            }
        }

        private const val TAG = "DevenWidget"

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            harmonyScore: Int,
            goalTitle: String
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_deven_command)
            views.setTextViewText(R.id.widget_harmony_badge, "HARMONY $harmonyScore% • 10/10")
            views.setTextViewText(R.id.widget_goal_text, goalTitle)

            views.setOnClickPendingIntent(
                R.id.widget_btn_omni_sync,
                createActionPendingIntent(context, ACTION_QUICK_OMNI_SYNC, 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_voice,
                createActionPendingIntent(context, ACTION_VOICE_COPILOT, 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_kill,
                createActionPendingIntent(context, ACTION_EMERGENCY_KILL, 103)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_quick_note,
                createActionPendingIntent(context, ACTION_QUICK_CAPTURE_NOTE, 104)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_quick_task,
                createActionPendingIntent(context, ACTION_QUICK_CAPTURE_TASK, 105)
            )
            manager.updateAppWidget(widgetId, views)
        }

        private fun createActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                this.action = action
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
