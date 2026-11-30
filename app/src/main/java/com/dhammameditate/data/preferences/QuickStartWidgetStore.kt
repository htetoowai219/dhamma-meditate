package com.dhammameditate.data.preferences

import android.content.Context

class QuickStartWidgetStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getSessionId(appWidgetId: Int): String? {
        return prefs.getString(keyFor(appWidgetId), null)?.takeIf { it.isNotBlank() }
    }

    fun setSessionId(appWidgetId: Int, sessionId: String) {
        val trimmed = sessionId.trim()
        require(trimmed.isNotEmpty()) { "Session ID must not be blank" }
        prefs.edit().putString(keyFor(appWidgetId), trimmed).apply()
    }

    fun removeWidget(appWidgetId: Int) {
        prefs.edit().remove(keyFor(appWidgetId)).apply()
    }

    fun removeWidgets(appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val editor = prefs.edit()
        for (id in appWidgetIds) {
            editor.remove(keyFor(id))
        }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "dhamma_meditate_prefs"
        private const val KEY_PREFIX = "widget_session_"

        private fun keyFor(appWidgetId: Int): String = "$KEY_PREFIX$appWidgetId"
    }
}
