package com.dailykhata.app

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LocalizationInstrumentationTest {
    @Test
    fun hindiAndEnglishResourcesResolveIndependently() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val hindiConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("hi"))
        }
        val englishConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("en"))
        }
        val hindi = context.createConfigurationContext(hindiConfig)
        val english = context.createConfigurationContext(englishConfig)
        assertEquals("आपका हिसाब", hindi.getString(R.string.home_title))
        assertEquals("Your Ledger", english.getString(R.string.home_title))
        assertEquals("डेलीखाता", hindi.getString(R.string.app_name))
        assertEquals("DailyKhata", english.getString(R.string.app_name))
    }
}
