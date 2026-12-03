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
        assertEquals(3500L, MoneyMath.balance(rows))
    }

    @Test
    fun pendingAndFailedRowsDoNotAffectBalancesOrTotals() {
        val rows = listOf(
            KhataTransaction(amountPaise = 10000, kind = "INCOME", paymentMode = "CASH"),
            KhataTransaction(amountPaise = 5000, kind = "INCOME", paymentMode = "CASH", transactionStatus = "PENDING"),
            KhataTransaction(amountPaise = 2000, kind = "EXPENSE", paymentMode = "CASH", transactionStatus = "FAILED")
        )
        assertEquals(10000L, MoneyMath.balance(rows))
        assertEquals(10000L, MoneyMath.total(rows, "INCOME"))
    }

    @Test
    fun transferPairIsNeutralAcrossCombinedAccounts() {
        val rows = listOf(
            KhataTransaction(amountPaise = 25000, kind = "TRANSFER_OUT", paymentMode = "CASH", transferGroupId = "transfer-1"),
            KhataTransaction(amountPaise = 25000, kind = "TRANSFER_IN", paymentMode = "BANK_TRANSFER", transferGroupId = "transfer-1")
        )
        assertEquals(0L, MoneyMath.balance(rows))
    }

    @Test
    fun categoryTotal() {
        val rows = listOf(KhataTransaction(amountPaise = 1234, kind = "INCOME", paymentMode = "CASH"))
        assertEquals(1234L, MoneyMath.total(rows, "INCOME"))
    }
}
