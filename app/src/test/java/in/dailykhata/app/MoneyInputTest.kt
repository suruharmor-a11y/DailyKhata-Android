package com.dailykhata.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyInputTest {
    @Test fun parsesRupeesIntoExactPaise() {
        assertEquals(12345L, MoneyInput.parsePaise("123.45"))
        assertEquals(100L, MoneyInput.parsePaise("1"))
        assertEquals(123450L, MoneyInput.parsePaise("1,234.50"))
    }

    @Test fun rejectsMoreThanTwoDecimalPlaces() {
        assertNull(MoneyInput.parsePaise("1.239"))
    }

    @Test fun rejectsInvalidZeroNegativeAndOverflow() {
        assertNull(MoneyInput.parsePaise("abc"))
        assertNull(MoneyInput.parsePaise("0"))
        assertNull(MoneyInput.parsePaise("-2"))
        assertNull(MoneyInput.parsePaise("999999999999999999999999"))
    }
}
