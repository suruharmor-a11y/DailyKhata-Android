package com.dailykhata.app

import com.dailykhata.app.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceCommandParserTest {
    @Test
    fun parsesUdharGivenAndPartyName() {
        val draft = VoiceCommandParser.parse("रामलाल को 500 रुपये उधार दिया")
        assertEquals("UDHAR_GIVEN", draft?.kind)
        assertEquals("रामलाल", draft?.party)
        assertEquals(50_000L, draft?.amountPaise)
    }

    @Test
    fun parsesCustomerPaymentAsRepaymentNotExpense() {
        val draft = VoiceCommandParser.parse("मोहन ने 1000 रुपये भुगतान किया")
        assertEquals("REPAYMENT_IN", draft?.kind)
        assertEquals("मोहन", draft?.party)
        assertEquals(100_000L, draft?.amountPaise)
    }

    @Test
    fun parsesOutgoingRepaymentSeparately() {
        val draft = VoiceCommandParser.parse("मैंने रामलाल को 700 रुपये भुगतान किया")
        assertEquals("REPAYMENT_OUT", draft?.kind)
        assertEquals("रामलाल", draft?.party)
        assertEquals(70_000L, draft?.amountPaise)
    }

    @Test
    fun parsesExpenseAndIncome() {
        assertEquals("EXPENSE", VoiceCommandParser.parse("आज का खर्च 1200 जोड़ो")?.kind)
        assertEquals("INCOME", VoiceCommandParser.parse("आज की कमाई 3800")?.kind)
    }

    @Test
    fun rejectsUnknownOrZeroAmount() {
        assertNull(VoiceCommandParser.parse("रामलाल से बात हुई"))
        assertNull(VoiceCommandParser.parse("खर्च 0 रुपये"))
    }
}
