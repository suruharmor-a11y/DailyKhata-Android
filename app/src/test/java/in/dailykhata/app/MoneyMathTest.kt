package com.dailykhata.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyMathTest {
    @Test
    fun exactBalanceInPaise() {
        val rows = listOf(
            KhataTransaction(amountPaise = 10000, kind = "INCOME", paymentMode = "CASH"),
            KhataTransaction(amountPaise = 2500, kind = "EXPENSE", paymentMode = "UPI"),
            KhataTransaction(amountPaise = 5000, kind = "UDHAR_GIVEN", paymentMode = "CASH"),
            KhataTransaction(amountPaise = 1000, kind = "REPAYMENT_IN", paymentMode = "CASH")
        )
        assertEquals(13500L, MoneyMath.balance(rows))
    }

    @Test
    fun categoryTotal() {
        val rows = listOf(KhataTransaction(amountPaise = 1234, kind = "INCOME", paymentMode = "CASH"))
        assertEquals(1234L, MoneyMath.total(rows, "INCOME"))
    }
}
