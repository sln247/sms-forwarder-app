package com.example

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForwarderUnitTest {

    @Test
    fun `sender filter matches bkash nagad 16216 rocket case-insensitively`() {
        assertTrue(SmsReceiver.isTargetSender("bKash"))
        assertTrue(SmsReceiver.isTargetSender("BKASH"))
        assertTrue(SmsReceiver.isTargetSender("Nagad"))
        assertTrue(SmsReceiver.isTargetSender("16216"))
        assertTrue(SmsReceiver.isTargetSender("DBBL-Rocket"))
        assertFalse(SmsReceiver.isTargetSender("GP-OFFER"))
        assertFalse(SmsReceiver.isTargetSender("+8801711000000"))
    }

    @Test
    fun `multipart sms parts are combined in order per sender with timestamp`() {
        val parts = listOf(
            SmsReceiver.SmsPart("bKash", "You have received Tk 500.00 ", 1700000000000L),
            SmsReceiver.SmsPart("bKash", "from 01700000000. TrxID ABC123XYZ", 1700000000000L),
            SmsReceiver.SmsPart("Nagad", "Money Received. Amount: Tk 1000.00 TxnID: 71AB23CD", 1700000005000L)
        )
        val combined = SmsReceiver.combineSmsPartsBySender(parts)
        assertEquals(2, combined.size)
        assertEquals(
            "You have received Tk 500.00 from 01700000000. TrxID ABC123XYZ",
            combined[0].message
        )
        assertEquals(1700000000000L, combined[0].timestampMillis)
        assertEquals(1700000005000L, combined[1].timestampMillis)
    }

    @Test
    fun `parses bkash received sms accurately and extracts amount and trxId`() {
        val msg = "You have received Tk 1,500.00 from 01711223344. Ref inv42. Fee Tk 0.00. Balance Tk 4,500.00. TrxID BL94K82MXP at 10/12/2026 14:30"
        val parsed = SmsParser.parseReceivedSms("bKash", msg, 1700000000000L)
        assertNotNull(parsed)
        assertEquals(PaymentProvider.BKASH, parsed!!.provider)
        assertEquals("Tk 1,500.00", parsed.amount)
        assertEquals("BL94K82MXP", parsed.transactionId)
        assertEquals(1700000000000L, parsed.receivedTimeMillis)
    }

    @Test
    fun `parses nagad and rocket received sms accurately`() {
        val nagadMsg = "Money Received. Amount: Tk 750.50 Sender: 01811223344. TxnID: 71NQ8821 at 10/12/2026 15:00. Balance: Tk 1200.00"
        val parsedNagad = SmsParser.parseReceivedSms("NAGAD", nagadMsg, 1700000010000L)
        assertNotNull(parsedNagad)
        assertEquals(PaymentProvider.NAGAD, parsedNagad!!.provider)
        assertEquals("Tk 750.50", parsedNagad.amount)
        assertEquals("71NQ8821", parsedNagad.transactionId)

        val rocketMsg = "Cash-In from A/C:019112233440 Tk2,000.00 TxnId: 9988776655 Date:10-DEC-26"
        val parsedRocket = SmsParser.parseReceivedSms("16216", rocketMsg, 1700000020000L)
        assertNotNull(parsedRocket)
        assertEquals(PaymentProvider.ROCKET, parsedRocket!!.provider)
        assertEquals("Tk 2,000.00", parsedRocket.amount)
        assertEquals("9988776655", parsedRocket.transactionId)
    }

    @Test
    fun `rejects non-received sms such as send money cash out and otp`() {
        val sendMoney = "Send Money Tk 500.00 to 01711223344 successful. Fee Tk 5.00. TrxID XY123456"
        val cashOut = "Cash Out Tk 1,000.00 to 01811223344 successful. TrxID CO123456"
        val otp = "Your OTP is 482910 for bKash login. Do not share this PIN."

        assertNull(SmsParser.parseReceivedSms("bKash", sendMoney, 1700000000000L))
        assertNull(SmsParser.parseReceivedSms("Nagad", cashOut, 1700000000000L))
        assertNull(SmsParser.parseReceivedSms("bKash", otp, 1700000000000L))
    }

    @Test
    fun `duplicate sms produces identical hash regardless of surrounding whitespace or case in sender`() {
        val hash1 = SmsParser.computeSmsHash("bKash", "You have received Tk 500.00 TrxID ABC12345")
        val hash2 = SmsParser.computeSmsHash("BKASH ", "  You have received Tk 500.00 TrxID ABC12345 ")
        assertEquals(hash1, hash2)
    }

    @Test
    fun `api client rejects invalid url and missing secret without auto-retry`() {
        val badUrlResult = SmsApiClient.postSms("not-a-url", "secret", "bKash", "msg")
        assertTrue(badUrlResult is SmsSendResult.Failure)
        val badUrlFailure = badUrlResult as SmsSendResult.Failure
        assertEquals(RelayErrorCategory.CLIENT_ERROR, badUrlFailure.errorCategory)
        assertFalse(badUrlFailure.isAutoRetryable)

        val noSecretResult = SmsApiClient.postSms(
            ForwarderStore.DEFAULT_CLOUD_API_URL,
            "",
            "bKash",
            "msg"
        )
        assertTrue(noSecretResult is SmsSendResult.Failure)
        val noSecretFailure = noSecretResult as SmsSendResult.Failure
        assertEquals(RelayErrorCategory.AUTH_ERROR, noSecretFailure.errorCategory)
        assertFalse(noSecretFailure.isAutoRetryable)
    }
}
