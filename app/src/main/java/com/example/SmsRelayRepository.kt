package com.example

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

sealed interface EnqueueSmsOutcome {
    data class Created(val entity: SmsRelayEntity) : EnqueueSmsOutcome
    data class Duplicate(val existing: SmsRelayEntity, val reason: String) : EnqueueSmsOutcome
}

class SmsRelayRepository private constructor(context: Context) {

    private val dao: SmsRelayDao = PayRelayDatabase.getInstance(context).smsRelayDao()
    private val insertMutex = Mutex()

    val allRelaysFlow: Flow<List<SmsRelayEntity>> = dao.observeAll()

    suspend fun getById(id: String): SmsRelayEntity? = dao.getById(id)

    suspend fun getPendingRelays(): List<SmsRelayEntity> =
        dao.getByStatus(SmsLogStatus.PENDING.name)

    suspend fun getFailedRelays(): List<SmsRelayEntity> =
        dao.getByStatus(SmsLogStatus.FAILED.name)

    suspend fun getUnfinishedRelays(): List<SmsRelayEntity> =
        dao.getUnfinishedRelays()

    suspend fun insertIfUnique(parsed: ParsedPaymentSms): EnqueueSmsOutcome {
        return insertMutex.withLock {
            val existingByHash = dao.findBySmsHash(parsed.smsHash)
            if (existingByHash != null) {
                return@withLock EnqueueSmsOutcome.Duplicate(
                    existing = existingByHash,
                    reason = "Duplicate SMS already recorded"
                )
            }

            if (!parsed.transactionId.isNullOrBlank()) {
                val existingByTrx = dao.findByTransactionId(parsed.transactionId)
                if (existingByTrx != null) {
                    return@withLock EnqueueSmsOutcome.Duplicate(
                        existing = existingByTrx,
                        reason = "Duplicate Transaction ID: ${parsed.transactionId}"
                    )
                }
            }

            val entity = SmsRelayEntity(
                id = UUID.randomUUID().toString(),
                sender = parsed.sender,
                provider = parsed.provider.name,
                rawMessage = parsed.rawMessage,
                amount = parsed.amount,
                transactionId = parsed.transactionId,
                smsHash = parsed.smsHash,
                receivedTimeMillis = parsed.receivedTimeMillis,
                status = SmsLogStatus.PENDING.name,
                httpCode = null,
                responseBody = null,
                retryCount = 0,
                lastRetryTimeMillis = null,
                errorDetails = null,
                errorCategory = RelayErrorCategory.NONE.name,
                lastAttemptedUrl = null,
                createdAtMillis = System.currentTimeMillis()
            )
            val insertedRow = dao.insertIgnore(entity)
            if (insertedRow == -1L) {
                val existing = dao.findBySmsHash(parsed.smsHash) ?: entity
                EnqueueSmsOutcome.Duplicate(
                    existing = existing,
                    reason = "Duplicate SMS already recorded"
                )
            } else {
                EnqueueSmsOutcome.Created(entity)
            }
        }
    }

    suspend fun markSuccess(
        id: String,
        httpCode: Int,
        responseBody: String?,
        retryCount: Int,
        lastRetryTimeMillis: Long?,
        attemptedUrl: String
    ) {
        dao.updateRelayOutcome(
            id = id,
            status = SmsLogStatus.SUCCESS.name,
            httpCode = httpCode,
            responseBody = responseBody,
            retryCount = retryCount,
            lastRetryTimeMillis = lastRetryTimeMillis,
            errorDetails = null,
            errorCategory = RelayErrorCategory.NONE.name,
            lastAttemptedUrl = attemptedUrl
        )
    }

    suspend fun markFailed(
        id: String,
        httpCode: Int?,
        responseBody: String?,
        retryCount: Int,
        lastRetryTimeMillis: Long?,
        errorDetails: String,
        errorCategory: RelayErrorCategory,
        attemptedUrl: String
    ) {
        dao.updateRelayOutcome(
            id = id,
            status = SmsLogStatus.FAILED.name,
            httpCode = httpCode,
            responseBody = responseBody,
            retryCount = retryCount,
            lastRetryTimeMillis = lastRetryTimeMillis,
            errorDetails = errorDetails,
            errorCategory = errorCategory.name,
            lastAttemptedUrl = attemptedUrl
        )
    }

    suspend fun markPendingRetry(
        id: String,
        retryCount: Int,
        lastRetryTimeMillis: Long?,
        errorDetails: String?,
        errorCategory: RelayErrorCategory = RelayErrorCategory.NONE,
        attemptedUrl: String? = null
    ) {
        val current = dao.getById(id) ?: return
        dao.updateRelayOutcome(
            id = id,
            status = SmsLogStatus.PENDING.name,
            httpCode = current.httpCode,
            responseBody = current.responseBody,
            retryCount = retryCount,
            lastRetryTimeMillis = lastRetryTimeMillis,
            errorDetails = errorDetails,
            errorCategory = errorCategory.name,
            lastAttemptedUrl = attemptedUrl ?: current.lastAttemptedUrl
        )
    }

    suspend fun clearSuccessfulLogs() {
        dao.clearSuccessfulLogs()
    }

    companion object {
        @Volatile
        private var instance: SmsRelayRepository? = null

        fun getInstance(context: Context): SmsRelayRepository {
            return instance ?: synchronized(this) {
                instance ?: SmsRelayRepository(context).also { instance = it }
            }
        }
    }
}
