package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val smsMessages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (smsMessages.isNullOrEmpty()) return

        val parts = smsMessages.mapNotNull { sms ->
            val sender = sms.originatingAddress
                ?: sms.displayOriginatingAddress
                ?: ""
            val body = sms.messageBody
                ?: sms.displayMessageBody
                ?: ""
            val timestamp = sms.timestampMillis
            if (sender.isBlank() && body.isBlank()) {
                null
            } else {
                SmsPart(sender = sender, body = body, timestampMillis = timestamp)
            }
        }

        val combinedMessages = combineSmsPartsBySender(parts)
        if (combinedMessages.isEmpty()) return

        val parsedPayments = combinedMessages.mapNotNull { combined ->
            SmsParser.parseReceivedSms(
                sender = combined.sender,
                rawMessage = combined.message,
                receivedTimeMillis = combined.timestampMillis
            )
        }

        if (parsedPayments.isEmpty()) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val store = ForwarderStore.getInstance(appContext)
                val repository = SmsRelayRepository.getInstance(appContext)
                val config = store.getConfig()

                for (parsed in parsedPayments) {
                    when (val outcome = repository.insertIfUnique(parsed)) {
                        is EnqueueSmsOutcome.Duplicate -> {
                            Log.i(TAG, "Skipped duplicate SMS: ${outcome.reason}")
                        }

                        is EnqueueSmsOutcome.Created -> {
                            val entity = outcome.entity
                            val idempotencyKey = entity.transactionId ?: entity.smsHash
                            when (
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
                                        retryCount = 0,
                                        lastRetryTimeMillis = null,
                                        attemptedUrl = config.cloudApiUrl
                                    )
                                }

                                is SmsSendResult.Failure -> {
                                    repository.markFailed(
                                        id = entity.id,
                                        httpCode = result.httpCode,
                                        responseBody = result.responseBody,
                                        retryCount = 0,
                                        lastRetryTimeMillis = null,
                                        errorDetails = result.reason,
                                        errorCategory = result.errorCategory,
                                        attemptedUrl = config.cloudApiUrl
                                    )
                                    if (result.isAutoRetryable) {
                                        SmsUploadWorker.enqueueAutoRetry(
                                            context = appContext,
                                            relayId = entity.id
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to process incoming SMS", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal data class SmsPart(
        val sender: String,
        val body: String,
        val timestampMillis: Long
    )

    internal data class CombinedSms(
        val sender: String,
        val message: String,
        val timestampMillis: Long
    )

    companion object {
        private const val TAG = "SmsReceiver"

        internal fun isTargetSender(sender: String): Boolean {
            return SmsParser.isTargetSender(sender)
        }

        internal fun combineMessagesBySender(parts: List<Pair<String, String>>): Map<String, String> {
            val grouped = linkedMapOf<String, StringBuilder>()
            for ((sender, body) in parts) {
                grouped.getOrPut(sender) { StringBuilder() }.append(body)
            }
            return grouped.mapValues { (_, builder) -> builder.toString() }
        }

        internal fun combineSmsPartsBySender(parts: List<SmsPart>): List<CombinedSms> {
            val groupedBodies = linkedMapOf<String, StringBuilder>()
            val groupedTimes = linkedMapOf<String, Long>()
            for (part in parts) {
                groupedBodies.getOrPut(part.sender) { StringBuilder() }.append(part.body)
                val existingTime = groupedTimes[part.sender] ?: 0L
                if (existingTime == 0L && part.timestampMillis > 0L) {
                    groupedTimes[part.sender] = part.timestampMillis
                }
            }
            return groupedBodies.map { (sender, builder) ->
                val ts = groupedTimes[sender]?.takeIf { it > 0L } ?: System.currentTimeMillis()
                CombinedSms(
                    sender = sender,
                    message = builder.toString(),
                    timestampMillis = ts
                )
            }
        }
    }
}
