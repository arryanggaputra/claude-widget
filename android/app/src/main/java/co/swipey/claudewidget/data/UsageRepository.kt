package co.swipey.claudewidget.data

import co.swipey.claudewidget.data.models.UsagePeriod
import co.swipey.claudewidget.data.models.UsageResult
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class UsageRepository(private val client: AnthropicClient) {

    private val formatter = DateTimeFormatter
        .ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
        .withZone(ZoneOffset.UTC)

    suspend fun getUsage(period: UsagePeriod): UsageResult {
        val now = ZonedDateTime.now(ZoneOffset.UTC)
        val start = when (period) {
            UsagePeriod.TODAY -> now.truncatedTo(ChronoUnit.DAYS)
            UsagePeriod.WEEK -> now.minusDays(7)
            UsagePeriod.MONTH -> now.minusDays(30)
        }
        return client.getUsage(
            startingAt = formatter.format(start),
            endingAt = formatter.format(now)
        )
    }
}
