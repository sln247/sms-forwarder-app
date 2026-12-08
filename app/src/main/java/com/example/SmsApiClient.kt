package com.example

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface SmsSendResult {
    data class Success(val httpCode: Int) : SmsSendResult
    data class RetryableFailure(val reason: String) : SmsSendResult
    data class PermanentFailure(val reason: String) : SmsSendResult
}

object SmsApiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun buildJsonPayload(sender: String, message: String): String {
        return JSONObject().apply {
            put("sender", sender)
            put("message", message)
        }.toString()
    }

    fun postSms(
        cloudApiUrl: String,
        apiSecretKey: String,
        sender: String,
        message: String
    ): SmsSendResult {
        val trimmedUrl = cloudApiUrl.trim()
        if (trimmedUrl.isEmpty() ||
            (!trimmedUrl.startsWith("http://", ignoreCase = true) &&
                !trimmedUrl.startsWith("https://", ignoreCase = true))
        ) {
            return SmsSendResult.PermanentFailure("Cloud API URL is missing or invalid")
        }

        val payloadJson = buildJsonPayload(sender = sender, message = message)
        val requestBody = payloadJson.toRequestBody(jsonMediaType)

        val requestBuilder = try {
            Request.Builder()
                .url(trimmedUrl)
                .post(requestBody)
                .addHeader("Content-Type", "application/json")
        } catch (e: IllegalArgumentException) {
            return SmsSendResult.PermanentFailure("Invalid URL: ${e.message ?: "malformed"}")
        }

        requestBuilder.addHeader("Authorization", "Bearer ${apiSecretKey.trim()}")

        return try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                when {
                    response.isSuccessful -> SmsSendResult.Success(response.code)
                    response.code == 408 || response.code == 429 || response.code >= 500 -> {
                        SmsSendResult.RetryableFailure("Server error HTTP ${response.code}")
                    }
                    else -> {
                        SmsSendResult.PermanentFailure("Rejected with HTTP ${response.code}")
                    }
                }
            }
        } catch (e: IOException) {
            SmsSendResult.RetryableFailure(e.message ?: "Network unavailable")
        } catch (e: Exception) {
            SmsSendResult.PermanentFailure(e.message ?: "Unexpected request error")
        }
    }
}
