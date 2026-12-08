package com.example

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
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
        val sender = inputData.getString(KEY_SENDER) ?: return Result.failure()
        val message = inputData.getString(KEY_MESSAGE) ?: return Result.failure()
        val logId = inputData.getString(KEY_LOG_ID)

        val store = ForwarderStore.getInstance(applicationContext)
        val config = store.getConfig()

        return when (
            val result = SmsApiClient.postSms(
                cloudApiUrl = config.cloudApiUrl,
                apiSecretKey = config.apiSecretKey,
                sender = sender,
                message = message
            )
        ) {
            is SmsSendResult.Success -> {
                logId?.let {
                    store.updateLogStatus(
                        logId = it,
                        status = SmsLogStatus.SUCCESS,
                        detail = "Delivered via retry (HTTP ${result.httpCode})"
                    )
                }
                Result.success()
            }

            is SmsSendResult.PermanentFailure -> {
                logId?.let {
                    store.updateLogStatus(
                        logId = it,
                        status = SmsLogStatus.FAILED,
                        detail = result.reason
                    )
                }
                Result.failure()
            }

            is SmsSendResult.RetryableFailure -> {
                if (runAttemptCount >= MAX_RETRY_ATTEMPTS) {
                    logId?.let {
                        store.updateLogStatus(
                            logId = it,
                            status = SmsLogStatus.FAILED,
                            detail = "Max retries reached: ${result.reason}"
                        )
                    }
                    Result.failure()
                } else {
                    logId?.let {
                        store.updateLogStatus(
                            logId = it,
                            status = SmsLogStatus.PENDING,
                            detail = "Waiting for network (attempt ${runAttemptCount + 1})"
                        )
                    }
                    Result.retry()
                }
            }
        }
    }

    companion object {
        const val KEY_SENDER = "sender"
        const val KEY_MESSAGE = "message"
        const val KEY_LOG_ID = "log_id"
        private const val MAX_RETRY_ATTEMPTS = 5

        fun enqueue(
            context: Context,
            sender: String,
            message: String,
            logId: String? = null
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val data = workDataOf(
                KEY_SENDER to sender,
                KEY_MESSAGE to message,
                KEY_LOG_ID to logId
            )

            val request = OneTimeWorkRequestBuilder<SmsUploadWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    30,
                    TimeUnit.SECONDS
                )
                .build()

            WorkManager.getInstance(context.applicationContext).enqueue(request)
        }
    }
}
