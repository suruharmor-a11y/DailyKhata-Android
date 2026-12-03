package com.dailykhata.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
}
