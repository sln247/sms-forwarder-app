package com.example

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SmsLogStatus {
    SUCCESS,
    PENDING,
    FAILED
}

enum class RelayErrorCategory {
    NONE,
    NETWORK,
    SERVER,
    ENDPOINT_NOT_FOUND,
    AUTH_ERROR,
    CLIENT_ERROR
}

@Entity(
    tableName = "sms_relays",
    indices = [
        Index(value = ["smsHash"], unique = true),
        Index(value = ["transactionId"]),
        Index(value = ["status"]),
        Index(value = ["receivedTimeMillis"])
    ]
)
data class SmsRelayEntity(
    @PrimaryKey val id: String,
    val sender: String,
    val provider: String,
    val rawMessage: String,
    val amount: String?,
    val transactionId: String?,
    val smsHash: String,
    val receivedTimeMillis: Long,
    val status: String,
    val httpCode: Int?,
    val responseBody: String?,
    val retryCount: Int,
    val lastRetryTimeMillis: Long?,
    val errorDetails: String?,
    val errorCategory: String,
    val lastAttemptedUrl: String?,
    val createdAtMillis: Long
) {
    val statusEnum: SmsLogStatus
        get() = runCatching { SmsLogStatus.valueOf(status) }.getOrDefault(SmsLogStatus.PENDING)

    val providerEnum: PaymentProvider
        get() = runCatching { PaymentProvider.valueOf(provider) }.getOrDefault(PaymentProvider.UNKNOWN)

    val errorCategoryEnum: RelayErrorCategory
        get() = runCatching { RelayErrorCategory.valueOf(errorCategory) }.getOrDefault(RelayErrorCategory.NONE)
}
