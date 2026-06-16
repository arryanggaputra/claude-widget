package co.swipey.claudewidget.data

import co.swipey.claudewidget.data.models.UsageDataPoint
import co.swipey.claudewidget.data.models.UsageResponse
import co.swipey.claudewidget.data.models.UsageResult
import co.swipey.claudewidget.data.models.UsageSummary
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder

class AnthropicClient(private val authRepository: AuthRepository) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val httpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(authRepository))
        .build()

    suspend fun validateKey(): UsageResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$BASE_URL/v1/models")
            .header("anthropic-version", ANTHROPIC_VERSION)
            .get()
            .build()
        try {
            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> UsageResult.Success(UsageSummary.Empty)
                    401 -> UsageResult.Error(UsageResult.ErrorType.INVALID_KEY, "Invalid API key")
                    else -> UsageResult.Error(UsageResult.ErrorType.UNKNOWN, "HTTP ${response.code}")
                }
            }
        } catch (e: IOException) {
            UsageResult.Error(UsageResult.ErrorType.NETWORK, e.message ?: "Network error")
        }
    }

    suspend fun getUsage(startingAt: String, endingAt: String): UsageResult = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/v1/organizations/usage_report/messages" +
            "?starting_at=${URLEncoder.encode(startingAt, "UTF-8")}" +
            "&ending_at=${URLEncoder.encode(endingAt, "UTF-8")}" +
            "&bucket_width=1d"
        val request = Request.Builder()
            .url(url)
            .header("anthropic-version", ANTHROPIC_VERSION)
            .get()
            .build()
        try {
            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> parseUsageResponse(response.body?.string() ?: "")
                    403 -> UsageResult.Error(
                        UsageResult.ErrorType.INSUFFICIENT_SCOPE,
                        "API key lacks usage read scope. Enable at console.anthropic.com → API Keys."
                    )
                    401 -> UsageResult.Error(UsageResult.ErrorType.INVALID_KEY, "Invalid API key")
                    else -> UsageResult.Error(UsageResult.ErrorType.UNKNOWN, "HTTP ${response.code}")
                }
            }
        } catch (e: IOException) {
            UsageResult.Error(UsageResult.ErrorType.NETWORK, e.message ?: "Network error")
        }
    }

    private fun parseUsageResponse(json: String): UsageResult {
        return try {
            val adapter = moshi.adapter(UsageResponse::class.java)
            val response = adapter.fromJson(json)
                ?: return UsageResult.Error(UsageResult.ErrorType.UNKNOWN, "Empty response")
            UsageResult.Success(aggregateUsage(response.data))
        } catch (e: Exception) {
            UsageResult.Error(UsageResult.ErrorType.UNKNOWN, "Parse error: ${e.message}")
        }
    }

    private fun aggregateUsage(data: List<UsageDataPoint>): UsageSummary {
        var totalInput = 0L
        var totalOutput = 0L
        var totalCost = 0.0
        for (point in data) {
            totalInput += point.totalInputTokens
            totalOutput += point.outputTokens
            totalCost += ModelPricing.estimateCost(
                point.model,
                point.totalInputTokens.toLong(),
                point.outputTokens.toLong()
            )
        }
        return UsageSummary(
            inputTokens = totalInput,
            outputTokens = totalOutput,
            totalTokens = totalInput + totalOutput,
            costUsd = totalCost
        )
    }

    companion object {
        private const val BASE_URL = "https://api.anthropic.com"
        private const val ANTHROPIC_VERSION = "2023-06-01"
    }
}

private class AuthInterceptor(private val authRepository: AuthRepository) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val key = authRepository.getKey()
            ?: return chain.proceed(chain.request())
        val request = chain.request().newBuilder()
            .header("Authorization", "Bearer $key")
            .build()
        return chain.proceed(request)
    }
}

object ModelPricing {
    private val inputPricePerMillion = mapOf(
        "claude-fable-5" to 10.0,
        "claude-opus-4-8" to 5.0,
        "claude-opus-4-7" to 5.0,
        "claude-opus-4-6" to 5.0,
        "claude-sonnet-4-6" to 3.0,
        "claude-haiku-4-5" to 1.0,
    )
    private val outputPricePerMillion = mapOf(
        "claude-fable-5" to 50.0,
        "claude-opus-4-8" to 25.0,
        "claude-opus-4-7" to 25.0,
        "claude-opus-4-6" to 25.0,
        "claude-sonnet-4-6" to 15.0,
        "claude-haiku-4-5" to 5.0,
    )

    fun estimateCost(model: String, inputTokens: Long, outputTokens: Long): Double {
        val inputPrice = inputPricePerMillion[model.lowercase()] ?: 5.0
        val outputPrice = outputPricePerMillion[model.lowercase()] ?: 25.0
        return (inputTokens * inputPrice + outputTokens * outputPrice) / 1_000_000.0
    }
}
