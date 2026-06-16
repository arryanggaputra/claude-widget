package co.swipey.claudewidget.data.models

import com.squareup.moshi.Json

data class UsageResponse(
    val data: List<UsageDataPoint>,
    @Json(name = "has_more") val hasMore: Boolean = false
)

data class UsageDataPoint(
    val timestamp: String = "",
    val model: String = "",
    @Json(name = "uncached_input_tokens") val uncachedInputTokens: Int = 0,
    @Json(name = "cache_creation_input_tokens") val cacheCreationInputTokens: Int = 0,
    @Json(name = "cache_read_input_tokens") val cacheReadInputTokens: Int = 0,
    @Json(name = "output_tokens") val outputTokens: Int = 0
) {
    val totalInputTokens: Int
        get() = uncachedInputTokens + cacheCreationInputTokens + cacheReadInputTokens
}

data class UsageSummary(
    val inputTokens: Long,
    val outputTokens: Long,
    val totalTokens: Long,
    val costUsd: Double
) {
    companion object {
        val Empty = UsageSummary(0L, 0L, 0L, 0.0)
    }
}

sealed class UsageResult {
    data class Success(val summary: UsageSummary) : UsageResult()
    data class Error(val type: ErrorType, val message: String) : UsageResult()
    object Loading : UsageResult()

    enum class ErrorType {
        NETWORK, INSUFFICIENT_SCOPE, INVALID_KEY, UNKNOWN
    }
}

enum class UsagePeriod { TODAY, WEEK, MONTH }
