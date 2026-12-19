package com.example

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: one tap opens FrostedShadeActivity immediately. */
class GlassWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = views(context)
        appWidgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    companion object {
        private fun views(context: Context): RemoteViews {
            val tap = PendingIntent.getActivity(
                context,
                0,
                Intent(context, ShadeLauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            return RemoteViews(context.packageName, R.layout.widget_glass).apply {
                setTextViewText(R.id.state, context.getString(R.string.widget_state_ready))
                setOnClickPendingIntent(R.id.root, tap)
            }
        }
    }
}
