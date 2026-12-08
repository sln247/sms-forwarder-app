package com.example

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `multipart sms parts are combined in order per sender`() {
        val parts = listOf(
            "bKash" to "You have received Tk 500.00 ",
            "bKash" to "from 01700000000. TrxID: ABC123",
            "Nagad" to "Cash In Tk 1000"
        )
        val combined = SmsReceiver.combineMessagesBySender(parts)
        assertEquals(2, combined.size)
        assertEquals(
            "You have received Tk 500.00 from 01700000000. TrxID: ABC123",
            combined["bKash"]
        )
        assertEquals("Cash In Tk 1000", combined["Nagad"])
    }
}
