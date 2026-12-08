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
            if (sender.isBlank() && body.isBlank()) null else sender to body
        }

        val combinedBySender = combineMessagesBySender(parts)
            .filterKeys { isTargetSender(it) }

        if (combinedBySender.isEmpty()) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val store = ForwarderStore.getInstance(appContext)
                val config = store.getConfig()

                combinedBySender.forEach { (sender, combinedMessage) ->
                    val logEntry = store.createPendingLog(
                        sender = sender,
                        rawMessage = combinedMessage,
                        detail = "Forwarding..."
                    )

                    when (
                        val result = SmsApiClient.postSms(
                            cloudApiUrl = config.cloudApiUrl,
                            apiSecretKey = config.apiSecretKey,
                            sender = sender,
                            message = combinedMessage
                        )
                    ) {
                        is SmsSendResult.Success -> {
                            store.updateLogStatus(
                                logId = logEntry.id,
                                status = SmsLogStatus.SUCCESS,
                                detail = "Delivered (HTTP ${result.httpCode})"
                            )
                        }

                        is SmsSendResult.RetryableFailure -> {
                            store.updateLogStatus(
                                logId = logEntry.id,
                                status = SmsLogStatus.PENDING,
                                detail = "Queued for retry: ${result.reason}"
                            )
                            SmsUploadWorker.enqueue(
                                context = appContext,
                                sender = sender,
                                message = combinedMessage,
                                logId = logEntry.id
                            )
                        }

                        is SmsSendResult.PermanentFailure -> {
                            store.updateLogStatus(
                                logId = logEntry.id,
                                status = SmsLogStatus.FAILED,
                                detail = result.reason
                            )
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

    companion object {
        private const val TAG = "SmsReceiver"
        private val TARGET_SENDERS = listOf("bkash", "nagad", "16216", "rocket")

        internal fun isTargetSender(sender: String): Boolean {
            return TARGET_SENDERS.any { keyword ->
                sender.contains(keyword, ignoreCase = true)
            }
        }

        internal fun combineMessagesBySender(parts: List<Pair<String, String>>): Map<String, String> {
            val grouped = linkedMapOf<String, StringBuilder>()
            for ((sender, body) in parts) {
                grouped.getOrPut(sender) { StringBuilder() }.append(body)
            }
            return grouped.mapValues { (_, builder) -> builder.toString() }
        }
    }
}
