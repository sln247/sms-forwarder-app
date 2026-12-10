package com.example

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsRelayDao {

    @Query("SELECT * FROM sms_relays ORDER BY receivedTimeMillis DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<SmsRelayEntity>>

    @Query("SELECT * FROM sms_relays WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SmsRelayEntity?

    @Query("SELECT * FROM sms_relays WHERE smsHash = :smsHash LIMIT 1")
    suspend fun findBySmsHash(smsHash: String): SmsRelayEntity?

    @Query("SELECT * FROM sms_relays WHERE transactionId = :transactionId LIMIT 1")
    suspend fun findByTransactionId(transactionId: String): SmsRelayEntity?

    @Query("SELECT * FROM sms_relays WHERE status = :status ORDER BY receivedTimeMillis ASC")
    suspend fun getByStatus(status: String): List<SmsRelayEntity>

    @Query("SELECT * FROM sms_relays WHERE status IN ('PENDING', 'FAILED') ORDER BY receivedTimeMillis ASC")
    suspend fun getUnfinishedRelays(): List<SmsRelayEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: SmsRelayEntity): Long

    @Query(
        """
        UPDATE sms_relays
        SET status = :status,
            httpCode = :httpCode,
            responseBody = :responseBody,
            retryCount = :retryCount,
            lastRetryTimeMillis = :lastRetryTimeMillis,
            errorDetails = :errorDetails,
            errorCategory = :errorCategory,
            lastAttemptedUrl = :lastAttemptedUrl
        WHERE id = :id
        """
    )
    suspend fun updateRelayOutcome(
        id: String,
        status: String,
        httpCode: Int?,
        responseBody: String?,
        retryCount: Int,
        lastRetryTimeMillis: Long?,
        errorDetails: String?,
        errorCategory: String,
        lastAttemptedUrl: String?
    )

    @Query("DELETE FROM sms_relays WHERE status = 'SUCCESS'")
    suspend fun clearSuccessfulLogs()

    @Query("DELETE FROM sms_relays")
    suspend fun clearAll()
}
