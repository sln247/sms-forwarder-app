package com.example

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface SmsSendResult {
    data class Success(
        val httpCode: Int,
        val responseBody: String?
    ) : SmsSendResult

    data class Failure(
        val httpCode: Int?,
        val responseBody: String?,
        val errorCategory: RelayErrorCategory,
        val reason: String,
        val isAutoRetryable: Boolean
    ) : SmsSendResult
}

data class EndpointCheckResult(
    val reachable: Boolean,
    val httpCode: Int?,
    val detail: String
)

object SmsApiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun buildJsonPayload(sender: String, message: String): String {
        return JSONObject().apply {
            put("sender", sender)
            put("message", message)
        }.toString()
    }

    fun verifyEndpoint(cloudApiUrl: String): EndpointCheckResult {
        val trimmedUrl = cloudApiUrl.trim()
        val parsed = trimmedUrl.toHttpUrlOrNull()
            ?: return EndpointCheckResult(
                reachable = false,
                httpCode = null,
                detail = "Invalid Cloud API URL format"
            )

        // Probe the base server / health or HEAD on endpoint without mutating payment state.
        val probeUrl = parsed.newBuilder().build()
        val request = Request.Builder()
            .url(probeUrl)
            .head()
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    404 -> EndpointCheckResult(
                        reachable = false,
                        httpCode = 404,
                        detail = "Endpoint verification returned HTTP 404 (Not Found)"
                    )
                    else -> EndpointCheckResult(
                        reachable = true,
                        httpCode = response.code,
                        detail = "Endpoint responded with HTTP ${response.code}"
                    )
                }
            }
        } catch (e: IOException) {
            EndpointCheckResult(
                reachable = false,
                httpCode = null,
                detail = e.message ?: "Endpoint unreachable"
            )
        } catch (e: Exception) {
            EndpointCheckResult(
                reachable = false,
                httpCode = null,
                detail = e.message ?: "Endpoint check error"
            )
        }
    }

    fun postSms(
        cloudApiUrl: String,
        apiSecretKey: String,
        sender: String,
        message: String,
        idempotencyKey: String? = null
    ): SmsSendResult {
        val trimmedUrl = cloudApiUrl.trim()
        if (trimmedUrl.isEmpty() || trimmedUrl.toHttpUrlOrNull() == null) {
            return SmsSendResult.Failure(
                httpCode = null,
                responseBody = null,
                errorCategory = RelayErrorCategory.CLIENT_ERROR,
                reason = "Cloud API URL is missing or invalid",
                isAutoRetryable = false
            )
        }

        val trimmedSecret = apiSecretKey.trim()
        if (trimmedSecret.isEmpty()) {
            return SmsSendResult.Failure(
                httpCode = null,
                responseBody = null,
                errorCategory = RelayErrorCategory.AUTH_ERROR,
                reason = "API Secret Key is missing",
                isAutoRetryable = false
            )
        }

        val payloadJson = buildJsonPayload(sender = sender, message = message)
        val requestBody = payloadJson.toRequestBody(jsonMediaType)

        val requestBuilder = try {
            Request.Builder()
                .url(trimmedUrl)
                .post(requestBody)
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer $trimmedSecret")
        } catch (e: IllegalArgumentException) {
            return SmsSendResult.Failure(
                httpCode = null,
                responseBody = null,
                errorCategory = RelayErrorCategory.CLIENT_ERROR,
                reason = "Invalid URL: ${e.message ?: "malformed"}",
                isAutoRetryable = false
            )
        }

        if (!idempotencyKey.isNullOrBlank()) {
            requestBuilder.addHeader("X-Idempotency-Key", idempotencyKey)
        }

        return try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val rawBody = runCatching { response.body?.string() }.getOrNull()
                    ?.trim()
                    ?.take(300)
                    ?.ifEmpty { null }

                when {
                    response.isSuccessful -> {
                        SmsSendResult.Success(
                            httpCode = response.code,
                            responseBody = rawBody
                        )
                    }

                    response.code == 401 || response.code == 403 -> {
                        SmsSendResult.Failure(
                            httpCode = response.code,
                            responseBody = rawBody,
                            errorCategory = RelayErrorCategory.AUTH_ERROR,
                            reason = "HTTP ${response.code}: Invalid API Secret or Unauthorized (auto-retry disabled)",
                            isAutoRetryable = false
                        )
                    }

                    response.code == 404 -> {
                        SmsSendResult.Failure(
                            httpCode = 404,
                            responseBody = rawBody,
                            errorCategory = RelayErrorCategory.ENDPOINT_NOT_FOUND,
                            reason = "HTTP 404: Endpoint not found — verify Cloud API URL",
                            isAutoRetryable = true
                        )
                    }

                    response.code == 408 || response.code == 429 || response.code >= 500 -> {
                        SmsSendResult.Failure(
                            httpCode = response.code,
                            responseBody = rawBody,
                            errorCategory = RelayErrorCategory.SERVER,
                            reason = "HTTP ${response.code}: Temporary server error${rawBody?.let { " ($it)" } ?: ""}",
                            isAutoRetryable = true
                        )
                    }

                    else -> {
                        SmsSendResult.Failure(
                            httpCode = response.code,
                            responseBody = rawBody,
                            errorCategory = RelayErrorCategory.CLIENT_ERROR,
                            reason = "HTTP ${response.code}: Request rejected${rawBody?.let { " ($it)" } ?: ""}",
                            isAutoRetryable = false
                        )
                    }
                }
            }
        } catch (e: IOException) {
            SmsSendResult.Failure(
                httpCode = null,
                responseBody = null,
                errorCategory = RelayErrorCategory.NETWORK,
                reason = "Network/Timeout error: ${e.message ?: "Connection failed"}",
                isAutoRetryable = true
            )
        } catch (e: Exception) {
            SmsSendResult.Failure(
                httpCode = null,
                responseBody = null,
                errorCategory = RelayErrorCategory.CLIENT_ERROR,
                reason = e.message ?: "Unexpected request error",
                isAutoRetryable = false
            )
        }
    }
}
