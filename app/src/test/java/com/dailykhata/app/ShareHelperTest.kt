package com.dailykhata.app

import org.junit.Assert.assertTrue
import org.junit.Test

class ShareHelperTest {
    @Test fun givenUdharMessageContainsCustomerAmountAndOutstanding() {
        val message = ShareHelper.udharMessage("UDHAR_GIVEN", "मोहन", 125000, 75000, 0L)
        assertTrue(message.contains("मोहन"))
        assertTrue(message.contains("₹1250.00"))
        assertTrue(message.contains("₹750.00"))
        assertTrue(message.contains("DailyKhata"))
    }

    @Test fun takenUdharMessageClearlyStatesCustomerOwesAmount() {
        val message = ShareHelper.udharMessage("UDHAR_TAKEN", "सीमा", 50000, 30000, 0L)
        assertTrue(message.contains("मैंने आपसे ₹500.00 उधार लिए हैं"))
        assertTrue(message.contains("बाकी राशि ₹300.00"))
    }

    @Test fun repaymentMessageShowsReceivedPaymentAndNewBalance() {
        val message = ShareHelper.udharMessage("REPAYMENT_IN", "रमेश", 20000, 10000, 0L)
        assertTrue(message.contains("₹200.00 जमा प्राप्त हुए"))
        assertTrue(message.contains("बाकी राशि ₹100.00"))
    }
}
