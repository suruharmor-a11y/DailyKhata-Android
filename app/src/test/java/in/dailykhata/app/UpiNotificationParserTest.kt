package com.dailykhata.app

import com.dailykhata.app.UpiNotificationParser
import org.junit.Assert.*
import org.junit.Test

class UpiNotificationParserTest {
    @Test fun parsesIncomingAmountAndPayerFromEnglishNotification() {
        val parsed = UpiNotificationParser.parse(
            listOf("Google Pay", "Payment received ₹1,250.50 from Rahul Sharma"),
            "Google Pay"
        )
        assertNotNull(parsed)
        assertEquals(125050L, parsed!!.amountPaise)
        assertEquals("IN", parsed.direction)
        assertEquals("Rahul Sharma", parsed.counterparty)
    }

    @Test fun parsesHindiPayerWhenPresent() {
        val parsed = UpiNotificationParser.parse(
            listOf("PhonePe", "मोहन ने आपको ₹500 भेजे"),
            "PhonePe"
        )
        assertNotNull(parsed)
        assertEquals(50000L, parsed!!.amountPaise)
        assertEquals("OUT", parsed.direction)
        assertEquals("मोहन", parsed.counterparty)
    }

    @Test fun doesNotInventPayerFromPaymentAppTitle() {
        val parsed = UpiNotificationParser.parse(
            listOf("Google Pay", "You received ₹500"),
            "Google Pay"
        )
        assertNotNull(parsed)
        assertEquals("", parsed!!.counterparty)
    }

    @Test fun ignoresNotificationsWithoutAmount() {
        assertNull(UpiNotificationParser.parse(listOf("Payment received"), "PhonePe"))
    }
}
