package com.example

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

enum class PaymentProvider(val displayName: String) {
    BKASH("bKash"),
    NAGAD("Nagad"),
    ROCKET("Rocket"),
    UNKNOWN("Unknown");

    companion object {
        fun fromSender(sender: String): PaymentProvider {
            return when {
                sender.contains("bkash", ignoreCase = true) -> BKASH
                sender.contains("nagad", ignoreCase = true) -> NAGAD
                sender.contains("16216", ignoreCase = true) ||
                    sender.contains("rocket", ignoreCase = true) -> ROCKET
                else -> UNKNOWN
            }
        }
    }
}

data class ParsedPaymentSms(
    val sender: String,
    val provider: PaymentProvider,
    val rawMessage: String,
    val amount: String?,
    val transactionId: String?,
    val receivedTimeMillis: Long,
    val smsHash: String
)

object SmsParser {

    private val TARGET_SENDERS = listOf("bkash", "nagad", "16216", "rocket")

    private val RECEIVED_INDICATORS = listOf(
        Regex("\\byou have received\\b", RegexOption.IGNORE_CASE),
        Regex("\\bmoney received\\b", RegexOption.IGNORE_CASE),
        Regex("\\bpayment received\\b", RegexOption.IGNORE_CASE),
        Regex("\\bcash[- ]?in received\\b", RegexOption.IGNORE_CASE),
        Regex("\\bcash[- ]?in\\b", RegexOption.IGNORE_CASE),
        Regex("\\breceived\\s+(?:tk\\.?|bdt|৳|from|amount)\\b", RegexOption.IGNORE_CASE),
        Regex("\\bcredited\\b", RegexOption.IGNORE_CASE),
        Regex("\\bcredit alert\\b", RegexOption.IGNORE_CASE),
        Regex("\\badd money\\b.*\\bsuccessful\\b", RegexOption.IGNORE_CASE)
    )

    private val NON_RECEIVED_EXCLUSIONS = listOf(
        Regex("\\byou have sent\\b", RegexOption.IGNORE_CASE),
        Regex("\\bsend money\\b", RegexOption.IGNORE_CASE),
        Regex("\\bcash[- ]?out\\b", RegexOption.IGNORE_CASE),
        Regex("\\bmobile recharge\\b", RegexOption.IGNORE_CASE),
        Regex("\\byour otp\\b", RegexOption.IGNORE_CASE),
        Regex("\\bone time pin\\b", RegexOption.IGNORE_CASE),
        Regex("\\bverification code\\b", RegexOption.IGNORE_CASE),
        Regex("\\bdo not share\\b", RegexOption.IGNORE_CASE)
    )

    private val CONTEXT_AMOUNT_REGEX = Regex(
        "(?:received|amount|cash[- ]?in|payment|credit(?:ed)?|add money)(?:\\s+(?:of|is|:))?\\s*(?:tk\\.?|bdt|৳)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:tk\\.?|bdt|৳)?",
        RegexOption.IGNORE_CASE
    )

    private val CURRENCY_AMOUNT_REGEX = Regex(
        "(?:tk\\.?|bdt|৳)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        RegexOption.IGNORE_CASE
    )

    private val TRX_ID_REGEX = Regex(
        "(?:trx\\s*id|txn\\s*id|tx\\s*id|transaction\\s*id)\\s*[:#-]?\\s*([A-Za-z0-9]{6,32})",
        RegexOption.IGNORE_CASE
    )

    fun isTargetSender(sender: String): Boolean {
        return TARGET_SENDERS.any { keyword ->
            sender.contains(keyword, ignoreCase = true)
        }
    }

    fun isReceivedPaymentSms(sender: String, message: String): Boolean {
        if (!isTargetSender(sender)) return false
        val normalized = message.trim()
        if (normalized.isEmpty()) return false

        val hasPositiveReceived = RECEIVED_INDICATORS.any { it.containsMatchIn(normalized) }
        if (!hasPositiveReceived) return false

        val explicitYouHaveReceived = Regex("\\byou have received\\b", RegexOption.IGNORE_CASE)
            .containsMatchIn(normalized)
        if (!explicitYouHaveReceived) {
            val isExcluded = NON_RECEIVED_EXCLUSIONS.any { it.containsMatchIn(normalized) }
            if (isExcluded) return false
        }

        return true
    }

    fun extractAmount(message: String): String? {
        val contextMatch = CONTEXT_AMOUNT_REGEX.find(message)
        val contextNumber = contextMatch?.groupValues?.getOrNull(1)?.takeIf { it.any(Char::isDigit) }
        if (contextNumber != null) {
            return "Tk $contextNumber"
        }

        val currencyMatch = CURRENCY_AMOUNT_REGEX.find(message)
        val currencyNumber = currencyMatch?.groupValues?.getOrNull(1)?.takeIf { it.any(Char::isDigit) }
        return currencyNumber?.let { "Tk $it" }
    }

    fun extractTransactionId(message: String): String? {
        return TRX_ID_REGEX.find(message)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun computeSmsHash(sender: String, rawMessage: String): String {
        val normalized = "${sender.trim().lowercase()}|${rawMessage.trim()}"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun parseReceivedSms(
        sender: String,
        rawMessage: String,
        receivedTimeMillis: Long
    ): ParsedPaymentSms? {
        if (!isReceivedPaymentSms(sender, rawMessage)) return null
        val provider = PaymentProvider.fromSender(sender)
        val amount = extractAmount(rawMessage)
        val trxId = extractTransactionId(rawMessage)
        val effectiveTime = if (receivedTimeMillis > 0L) receivedTimeMillis else System.currentTimeMillis()
        return ParsedPaymentSms(
            sender = sender.trim(),
            provider = provider,
            rawMessage = rawMessage,
            amount = amount,
            transactionId = trxId,
            receivedTimeMillis = effectiveTime,
            smsHash = computeSmsHash(sender, rawMessage)
        )
    }
}
