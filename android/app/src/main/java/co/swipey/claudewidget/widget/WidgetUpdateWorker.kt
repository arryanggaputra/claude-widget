package co.swipey.claudewidget.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import co.swipey.claudewidget.data.AnthropicClient
import co.swipey.claudewidget.data.AuthRepository
import co.swipey.claudewidget.data.UsageRepository
import co.swipey.claudewidget.data.models.UsagePeriod
import co.swipey.claudewidget.data.models.UsageResult

class WidgetUpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val authRepo = AuthRepository(applicationContext)
        if (!authRepo.hasKey()) return Result.success()

        val client = AnthropicClient(authRepo)
        val repo = UsageRepository(client)

        val result = repo.getUsage(UsagePeriod.TODAY)
        if (result is UsageResult.Success) {
            val summary = result.summary
            applicationContext.getSharedPreferences("widget_cache", Context.MODE_PRIVATE)
                .edit()
                .putLong("input_tokens", summary.inputTokens)
                .putLong("output_tokens", summary.outputTokens)
                .putFloat("cost_usd", summary.costUsd.toFloat())
                .apply()

            val manager = AppWidgetManager.getInstance(applicationContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(applicationContext, UsageWidget::class.java)
            )
            if (ids.isNotEmpty()) {
                UsageWidget().onUpdate(applicationContext, manager, ids)
            }
        }

        return Result.success()
    }
}
