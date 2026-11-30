package com.dhammameditate.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.dhammameditate.DhammaMeditateApp
import com.dhammameditate.MainActivity
import com.dhammameditate.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object QuickStartWidgetUpdater {
    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun updateWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        val container = (appContext as? DhammaMeditateApp)?.container ?: return
        val storedSessionId = container.quickStartWidgetStore.getSessionId(appWidgetId)
        val session = if (storedSessionId != null) {
            withContext(Dispatchers.IO) {
                container.sessionRepository.getSession(storedSessionId)
            }
        } else {
            null
        }
        val state = QuickStartWidgetModel.resolve(storedSessionId, session)
        val localizedContext = container.appLanguageStore.localizedContext(appContext)
        val views = buildRemoteViews(
            appContext = appContext,
            localizedContext = localizedContext,
            appWidgetId = appWidgetId,
            state = state
        )
        AppWidgetManager.getInstance(appContext).updateAppWidget(appWidgetId, views)
    }

    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val widgetIds = manager.getAppWidgetIds(
            ComponentName(appContext, QuickStartWidgetProvider::class.java)
        )
        for (widgetId in widgetIds) {
            updateWidget(appContext, widgetId)
        }
    }

    fun refreshAllAsync(context: Context) {
        val appContext = context.applicationContext
        refreshScope.launch {
            runCatching {
                refreshAll(appContext)
            }
        }
    }

    private fun buildRemoteViews(
        appContext: Context,
        localizedContext: Context,
        appWidgetId: Int,
        state: QuickStartWidgetState
    ): RemoteViews {
        val views = RemoteViews(appContext.packageName, R.layout.widget_quick_start)
        when (state) {
            is QuickStartWidgetState.Configured -> {
                views.setTextViewText(R.id.widget_session_title, state.title)
                views.setTextViewText(
                    R.id.widget_session_subtitle,
                    QuickStartWidgetModel.formatCompactDurationMs(state.targetDurationMs)
                )
                views.setViewVisibility(R.id.widget_play_icon, View.VISIBLE)
                views.setContentDescription(
                    R.id.widget_play_icon,
                    localizedContext.getString(R.string.widget_play_cd)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    buildLaunchPendingIntent(
                        appContext = appContext,
                        appWidgetId = appWidgetId,
                        sessionId = state.sessionId
                    )
                )
            }

            QuickStartWidgetState.SessionRemoved -> {
                views.setTextViewText(
                    R.id.widget_session_title,
                    localizedContext.getString(R.string.widget_session_removed)
                )
                views.setTextViewText(
                    R.id.widget_session_subtitle,
                    localizedContext.getString(R.string.widget_tap_to_choose)
                )
                views.setViewVisibility(R.id.widget_play_icon, View.GONE)
                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    buildConfigurePendingIntent(appContext, appWidgetId)
                )
            }

            QuickStartWidgetState.Unconfigured -> {
                views.setTextViewText(
                    R.id.widget_session_title,
                    localizedContext.getString(R.string.widget_quick_start_label)
                )
                views.setTextViewText(
                    R.id.widget_session_subtitle,
                    localizedContext.getString(R.string.widget_tap_to_choose)
                )
                views.setViewVisibility(R.id.widget_play_icon, View.GONE)
                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    buildConfigurePendingIntent(appContext, appWidgetId)
                )
            }
        }
        return views
    }

    private fun buildLaunchPendingIntent(
        appContext: Context,
        appWidgetId: Int,
        sessionId: String
    ): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            action = MainActivity.ACTION_QUICK_START_WIDGET
            data = Uri.parse("dhammameditate://widget/$appWidgetId")
            putExtra(MainActivity.EXTRA_WIDGET_SESSION_ID, sessionId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildConfigurePendingIntent(
        appContext: Context,
        appWidgetId: Int
    ): PendingIntent {
        val intent = Intent(appContext, QuickStartWidgetConfigActivity::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            data = Uri.parse("dhammameditate://widget-config/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            appContext,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
