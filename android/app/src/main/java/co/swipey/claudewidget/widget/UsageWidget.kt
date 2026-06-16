package co.swipey.claudewidget.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import androidx.work.*
import co.swipey.claudewidget.R
import java.util.concurrent.TimeUnit

class UsageWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences("widget_cache", Context.MODE_PRIVATE)
        val inputTokens = prefs.getLong("input_tokens", 0L)
        val outputTokens = prefs.getLong("output_tokens", 0L)
        val costUsd = prefs.getFloat("cost_usd", 0f).toDouble()

        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_usage)
            views.setTextViewText(
                R.id.widget_tokens,
                "↑${formatTokens(inputTokens)} / ↓${formatTokens(outputTokens)}"
            )
            views.setTextViewText(
                R.id.widget_cost,
                "${formatCost(costUsd)} today"
            )
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    override fun onEnabled(context: Context) {
        scheduleUpdates(context)
    }

    override fun onDisabled(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    companion object {
        private const val WORK_NAME = "usage_widget_update"

        fun scheduleUpdates(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(30, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}

private fun formatTokens(count: Long): String = when {
    count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000 -> "%.1fK".format(count / 1_000.0)
    else -> count.toString()
}

private fun formatCost(costUsd: Double): String =
    if (costUsd < 0.01) "$%.4f".format(costUsd) else "$%.2f".format(costUsd)
