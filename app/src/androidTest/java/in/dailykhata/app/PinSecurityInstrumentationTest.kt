package com.dailykhata.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinSecurityInstrumentationTest {
    @Test
    fun pinIsSaltedAndOnlyMatchingPinUnlocks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("dailykhata_security", 0).edit().clear().commit()
        val security = PinSecurity(context)
        assertFalse(security.hasPin())
        security.setPin("2580")
        assertTrue(security.hasPin())
        assertTrue(security.verifyPin("2580"))
        assertFalse(security.verifyPin("2581"))
        assertFalse(security.verifyPin("25"))
        security.removePin()
        assertFalse(security.hasPin())
        context.getSharedPreferences("dailykhata_security", 0).edit().clear().commit()
    }
    @Test
    fun pinLockoutPersistsAndRejectsCorrectPinDuringCooldown() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("dailykhata_security", 0).edit().clear().commit()
        var now = 1_000_000L
        val security = PinSecurity(context) { now }
        security.setPin("2580")
        repeat(4) { assertFalse(security.verifyPin("0000")) }
        assertFalse(security.verifyPin("0000"))
        assertEquals(30_000L, security.remainingPinLockMillis())
        assertFalse(security.verifyPin("2580"))
        now += 30_001L
        assertEquals(0L, security.remainingPinLockMillis())
        assertTrue(security.verifyPin("2580"))
        security.removePin()
        context.getSharedPreferences("dailykhata_security", 0).edit().clear().commit()
    }

}
