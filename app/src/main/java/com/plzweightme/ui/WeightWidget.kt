package com.plzweightme.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.plzweightme.MainActivity
import com.plzweightme.R
import com.plzweightme.app
import com.plzweightme.core.Kg
import com.plzweightme.core.Mood
import java.time.LocalDate

/** The latest weight on the home screen, with the face and a button to log. */
class WeightWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        manager.updateAppWidget(ids, views(context))

    companion object {
        /** After anything that changes what it shows. */
        fun update(context: Context) {
            // Some tablets and TVs have no widgets.
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, WeightWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context))
        }

        private fun views(context: Context): RemoteViews {
            val entries = context.app.store.all()
            val mood = Mood.of(entries, context.app.prefs.goal(entries), LocalDate.now())
            val weight = entries.firstOrNull()?.let { Kg.text(it.grams) } ?: context.getString(R.string.empty_title)
            return RemoteViews(context.packageName, R.layout.widget).apply {
                setTextViewText(R.id.widget_weight, weight)
                setTextViewText(R.id.widget_face, mood.face)
                setOnClickPendingIntent(android.R.id.background, open(context, Intent.ACTION_MAIN))
                setOnClickPendingIntent(R.id.widget_add, open(context, MainActivity.ACTION_ADD))
            }
        }

        private fun open(context: Context, action: String) = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
