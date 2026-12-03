package com.dailykhata.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecurityExportInstrumentedTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun pinLockoutPersistsAndRejectsCorrectPinDuringCooldown() {
        val security = PinSecurity(context)
        security.removePin()
        security.setPin("2580")
        repeat(5) { assertFalse(security.verifyPin("0000")) }
        assertTrue(security.remainingPinLockMillis() > 0L)
        assertFalse("Correct PIN must not bypass active cooldown", security.verifyPin("2580"))
        security.removePin()
    }

    @Test
    fun biometricKeystoreCipherRequiresPromptAuthentication() {
        val security = PinSecurity(context)
        security.removePin()
        security.setPin("2580")
        val cipher = security.biometricEnrollmentCipher()
        val failure = runCatching { security.completeBiometricEnrollment(cipher) }.exceptionOrNull()
        assertTrue(
            "Keystore encryption must be blocked until biometric CryptoObject authentication",
            failure is java.security.UserNotAuthenticatedException
        )
        assertFalse(security.biometricEnabled())
        security.removePin()
    }

    @Test
    fun pdfExportProducesReadableMultiPageDocumentWithHindiContent() {
        val rows = (0 until 45).map { index ->
            KhataTransaction(
                id = index.toLong() + 1L,
                amountPaise = 12550L + index,
                kind = if (index % 2 == 0) "INCOME" else "EXPENSE",
                paymentMode = if (index % 2 == 0) "UPI" else "CASH",
                party = "हिंदी पार्टी $index",
                note = "लेन-देन विवरण $index",
                category = "OTHER",
                createdAt = 1_700_000_000_000L + index * 60_000L,
                fingerprint = "pdf-$index"
            )
        }
        val file = File(context.cacheDir, "dailykhata-export-test.pdf")
        FileOutputStream(file).use { ReportExport.writePdf(it, rows) }
        assertTrue(file.length() > 1000L)
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        PdfRenderer(descriptor).use { renderer ->
            assertEquals(2, renderer.pageCount)
            renderer.openPage(0).use { page ->
                val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                assertTrue("Rendered PDF page should contain text/graphics", pixels.any { it != -1 })
                bitmap.recycle()
            }
        }
        file.delete()
    }

    @Test
    fun keyAppResourcesResolveInHindiAndEnglishConfigurations() {
        fun localized(language: String): Context {
            val config = Configuration(context.resources.configuration)
            config.setLocale(Locale.forLanguageTag(language))
            return context.createConfigurationContext(config)
        }
        val hindi = localized("hi")
        val english = localized("en")
        assertEquals("सेटिंग्स", hindi.getString(R.string.settings))
        assertEquals("Settings", english.getString(R.string.settings))
        assertEquals("रिपोर्ट", hindi.getString(R.string.nav_reports))
        assertEquals("Reports", english.getString(R.string.nav_reports))
        assertEquals("अनलॉक", hindi.getString(R.string.unlock))
        assertEquals("Unlock", english.getString(R.string.unlock))
        assertEquals("CSV निर्यात", hindi.getString(R.string.csv_export))
        assertEquals("Export CSV", english.getString(R.string.csv_export))
    }
}
