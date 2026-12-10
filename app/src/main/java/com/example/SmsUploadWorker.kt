package com.example

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class SmsUploadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val relayId = inputData.getString(KEY_RELAY_ID) ?: return Result.failure()
        val isManualRetry = inputData.getBoolean(KEY_IS_MANUAL_RETRY, false)

        val repository = SmsRelayRepository.getInstance(applicationContext)
        val store = ForwarderStore.getInstance(applicationContext)
        val entity = repository.getById(relayId) ?: return Result.failure()

        // Never relay a payment again if already delivered.
        if (entity.statusEnum == SmsLogStatus.SUCCESS) {
            return Result.success()
        }

        // Enforce maximum automatic retry limit.
        if (!isManualRetry && entity.retryCount >= MAX_AUTO_RETRY_LIMIT) {
            repository.markFailed(
                id = entity.id,
                httpCode = entity.httpCode,
                responseBody = entity.responseBody,
                retryCount = entity.retryCount,
                lastRetryTimeMillis = entity.lastRetryTimeMillis,
                errorDetails = "Max automatic retry limit ($MAX_AUTO_RETRY_LIMIT) reached",
                errorCategory = entity.errorCategoryEnum,
                attemptedUrl = entity.lastAttemptedUrl ?: store.getConfig().cloudApiUrl
            )
            return Result.failure()
        }

        // Do not auto-retry 401/403 Auth failures until user fixes secret or triggers manual retry.
        if (!isManualRetry && entity.errorCategoryEnum == RelayErrorCategory.AUTH_ERROR) {
            return Result.failure()
        }

        val config = store.getConfig()
        val attemptTime = System.currentTimeMillis()

        // HTTP 404 endpoint check before retrying.
        if (entity.errorCategoryEnum == RelayErrorCategory.ENDPOINT_NOT_FOUND) {
            val urlChanged = !entity.lastAttemptedUrl.isNullOrBlank() &&
                entity.lastAttemptedUrl != config.cloudApiUrl
            if (!urlChanged) {
                val check = SmsApiClient.verifyEndpoint(config.cloudApiUrl)
                if (check.httpCode == 404) {
                    val nextCount = entity.retryCount + 1
                    repository.markFailed(
                        id = entity.id,
                        httpCode = 404,
                        responseBody = entity.responseBody,
                        retryCount = nextCount,
                        lastRetryTimeMillis = attemptTime,
                        errorDetails = "Endpoint verification confirmed HTTP 404. Update Cloud API URL before retrying.",
                        errorCategory = RelayErrorCategory.ENDPOINT_NOT_FOUND,
                        attemptedUrl = config.cloudApiUrl
                    )
                    return Result.failure()
                }
            }
        }

        val nextRetryCount = entity.retryCount + 1
        repository.markPendingRetry(
            id = entity.id,
            retryCount = nextRetryCount,
            lastRetryTimeMillis = attemptTime,
            errorDetails = "Retrying attempt #$nextRetryCount...",
            errorCategory = entity.errorCategoryEnum,
            attemptedUrl = config.cloudApiUrl
        )

        val idempotencyKey = entity.transactionId ?: entity.smsHash
        return when (
            val result = SmsApiClient.postSms(
                cloudApiUrl = config.cloudApiUrl,
                apiSecretKey = config.apiSecretKey,
                sender = entity.sender,
                message = entity.rawMessage,
                idempotencyKey = idempotencyKey
            )
        ) {
            is SmsSendResult.Success -> {
                repository.markSuccess(
                    id = entity.id,
                    httpCode = result.httpCode,
                    responseBody = result.responseBody,
                    retryCount = nextRetryCount,
                    lastRetryTimeMillis = attemptTime,
                    attemptedUrl = config.cloudApiUrl
                )
                Result.success()
            }

            is SmsSendResult.Failure -> {
                repository.markFailed(
                    id = entity.id,
                    httpCode = result.httpCode,
                    responseBody = result.responseBody,
                    retryCount = nextRetryCount,
                    lastRetryTimeMillis = attemptTime,
                    errorDetails = result.reason,
                    errorCategory = result.errorCategory,
                    attemptedUrl = config.cloudApiUrl
                )

                val canContinueAutoRetry = result.isAutoRetryable &&
                    result.errorCategory != RelayErrorCategory.ENDPOINT_NOT_FOUND &&
                    nextRetryCount < MAX_AUTO_RETRY_LIMIT

                if (!isManualRetry && canContinueAutoRetry) {
                    Result.retry()
                } else if (isManualRetry && canContinueAutoRetry) {
                    // Hand off to automatic backoff queue if manual retry hit a transient network issue.
                    enqueueAutoRetry(applicationContext, entity.id)
                    Result.failure()
                } else {
                    Result.failure()
                }
            }
        }
    }

    companion object {
        const val KEY_RELAY_ID = "relay_id"
        const val KEY_IS_MANUAL_RETRY = "is_manual_retry"
        const val MAX_AUTO_RETRY_LIMIT = 5
        private const val BACKOFF_DELAY_SECONDS = 30L

        private fun uniqueWorkName(relayId: String): String = "sms_relay_$relayId"

        fun enqueueAutoRetry(
            context: Context,
            relayId: String
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val data = workDataOf(
                KEY_RELAY_ID to relayId,
                KEY_IS_MANUAL_RETRY to false
            )

            val request = OneTimeWorkRequestBuilder<SmsUploadWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    BACKOFF_DELAY_SECONDS,
                    TimeUnit.SECONDS
                )
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                uniqueWorkName(relayId),
                ExistingWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueManualRetry(
            context: Context,
            relayId: String
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val data = workDataOf(
                KEY_RELAY_ID to relayId,
                KEY_IS_MANUAL_RETRY to true
            )

            val request = OneTimeWorkRequestBuilder<SmsUploadWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                uniqueWorkName(relayId),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        suspend fun recoverPendingAndRetryable(context: Context) {
            val repository = SmsRelayRepository.getInstance(context)
            val unfinished = repository.getUnfinishedRelays()
            for (entity in unfinished) {
                val isPending = entity.statusEnum == SmsLogStatus.PENDING
                val isRetryableFailure = entity.statusEnum == SmsLogStatus.FAILED &&
                    (entity.errorCategoryEnum == RelayErrorCategory.NETWORK ||
                        entity.errorCategoryEnum == RelayErrorCategory.SERVER) &&
                    entity.retryCount < MAX_AUTO_RETRY_LIMIT

                if (isPending || isRetryableFailure) {
                    enqueueAutoRetry(context, entity.id)
                }
            }
        }
    }
}
