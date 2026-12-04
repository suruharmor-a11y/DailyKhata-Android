package com.dailykhata.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.security.keystore.UserNotAuthenticatedException
import androidx.biometric.BiometricManager
import org.junit.Assume.assumeTrue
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
        context.getSharedPreferences("dailykhata_security", Context.MODE_PRIVATE).edit().clear().commit()
        val security = PinSecurity(context)
        security.setPin("2580")
        repeat(5) { assertFalse(security.verifyPin("0000")) }
        val remaining = security.remainingPinLockMillis()
        assertTrue("Fifth failed attempt must activate a cooldown; remaining=$remaining", remaining > 0L)
        assertFalse("Correct PIN must not bypass active cooldown", security.verifyPin("2580"))
        assertTrue("Cooldown must remain active after correct PIN attempt", security.remainingPinLockMillis() > 0L)
        security.removePin()
        context.getSharedPreferences("dailykhata_security", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun biometricKeystoreCipherRequiresPromptAuthentication() {
        val manager = BiometricManager.from(context)
        // Clean CI emulators have no enrolled fingerprint; enrollment is correctly unavailable.
        assumeTrue(
            "Requires an enrolled strong biometric",
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        )
        context.getSharedPreferences("dailykhata_security", Context.MODE_PRIVATE).edit().clear().commit()
        val security = PinSecurity(context)
        security.setPin("2580")
        val cipher = security.biometricEnrollmentCipher()
        val failure = runCatching { security.completeBiometricEnrollment(cipher) }.exceptionOrNull()
        assertTrue(
            "Keystore encryption must be blocked until biometric CryptoObject authentication",
            failure is UserNotAuthenticatedException
        )
        assertFalse(security.biometricEnabled())
        security.removePin()
        context.getSharedPreferences("dailykhata_security", Context.MODE_PRIVATE).edit().clear().commit()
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

    private val allStringKeys = listOf(
        "app_name",
        "language",
        "english",
        "hindi",
        "settings",
        "app_lock_biometric",
        "pin_create_hint",
        "new_pin",
        "confirm_pin",
        "enable_pin_lock",
        "pin_enabled",
        "biometric_unlock",
        "biometric_available",
        "biometric_unavailable",
        "csv_export",
        "pdf_export",
        "daily_share",
        "monthly_share",
        "nav_home",
        "nav_transactions",
        "nav_khata",
        "nav_reports",
        "nav_settings",
        "home_title",
        "net_balance",
        "total_income",
        "total_expense",
        "cash",
        "upi",
        "bank",
        "udhar_given_remaining",
        "udhar_taken_remaining",
        "total_outstanding",
        "net_status",
        "today_summary",
        "income_expense_summary",
        "month_summary",
        "recent_transactions",
        "party_ledger",
        "transactions_count",
        "daily_report",
        "monthly_report",
        "custom_date_report",
        "start_date",
        "end_date",
        "show_report",
        "selected_period",
        "custom_share",
        "category_totals",
        "share_message",
        "share",
        "close",
        "transaction",
        "amount",
        "party",
        "description",
        "category",
        "save",
        "cancel",
        "edit",
        "delete",
        "appearance",
        "choose_theme",
        "dark",
        "light",
        "system",
        "notification_access",
        "active",
        "not_allowed",
        "change_permission",
        "enable_notification_access",
        "upi_notifications_note",
        "upi_review_inbox",
        "upi_review_note",
        "open_upi_inbox",
        "backup_restore",
        "backup_note",
        "open_backup",
        "data_management",
        "transactions_label",
        "parties_label",
        "room_storage_note",
        "data_security_info",
        "app_information",
        "android_app_info",
        "your_data",
        "data_privacy_text",
        "party_management",
        "new_party",
        "no_mobile",
        "change",
        "remove",
        "party_name",
        "mobile_optional",
        "udhar_payment",
        "choose_party",
        "udhar_given",
        "udhar_taken",
        "save_udhar",
        "udhar_records",
        "original_amount",
        "paid_remaining",
        "record_collection",
        "record_payment",
        "change_payment",
        "delete_payment",
        "delete_payment_text",
        "new_amount",
        "update",
        "payment_collection",
        "upi_confirm_inbox",
        "upi_review_note_long",
        "pending",
        "history",
        "no_settled_upi",
        "no_pending_upi",
        "amount_label",
        "details_label",
        "date_label",
        "confirm_income",
        "confirm_expense",
        "reject",
        "status_classification",
        "check_details",
        "correct_amount",
        "party_details",
        "confirm_save",
        "restore_confirm",
        "restore_warning",
        "restore",
        "backup_passphrase",
        "passphrase_note",
        "save_encrypted_backup",
        "restore_backup",
        "backup_check_note",
        "pin_prompt",
        "pin_label",
        "unlock",
        "pin_wrong",
        "pin_invalid",
        "biometric_failed",
        "party_first_add",
        "total_credit_given",
        "total_credit_taken",
        "total_recovered",
        "total_paid",
        "current_receivable",
        "current_payable",
        "net_balance_amount",
        "party_report_date",
        "credit_history",
        "open_udhar",
        "open_ledger",
        "current_pin",
        "change_pin",
        "disable_pin",
        "lock_now",
        "daily_income",
        "daily_expense",
        "daily_cash_net",
        "daily_upi_net",
        "daily_credit_given",
        "daily_credit_taken",
        "daily_recovered",
        "daily_paid",
        "monthly_income",
        "monthly_expense",
        "monthly_cash_net",
        "monthly_upi_net",
        "monthly_credit_given",
        "monthly_credit_taken",
        "monthly_recovered",
        "monthly_paid",
        "app_version",
        "package_name",
        "period_transactions",
        "share_report",
        "party_report_title",
        "period_label",
        "income_in_period",
        "expense_in_period",
        "remaining_receivable",
        "remaining_payable",
        "credit_given_label",
        "credit_taken_label",
        "payment_amount_mode"
    )

    @Test
    fun everyStringResourceExistsInBothHindiAndEnglish() {
        val hindiConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("hi")) }
        val englishConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("en")) }
        val hindi = context.createConfigurationContext(hindiConfig)
        val english = context.createConfigurationContext(englishConfig)
        assertEquals(186, allStringKeys.size)
        allStringKeys.forEach { key ->
            val id = context.resources.getIdentifier(key, "string", context.packageName)
            assertTrue("Missing default string resource: $key", id != 0)
            assertTrue("Missing Hindi string resource: $key", hindi.resources.getIdentifier(key, "string", context.packageName) != 0)
            assertTrue("Missing English string resource: $key", english.resources.getIdentifier(key, "string", context.packageName) != 0)
            hindi.getString(id)
            english.getString(id)
        }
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
