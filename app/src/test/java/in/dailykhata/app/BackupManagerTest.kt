package com.dailykhata.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupManagerTest {
    private val sample = listOf(
        KhataTransaction(id = 1, amountPaise = 12550, kind = "INCOME", paymentMode = "UPI", party = "राम", note = "बिक्री")
    )

    @Test fun encryptedBackupRoundTripsExactly() {
        val encrypted = BackupManager.encryptJson(sample, "strong-passphrase-2026")
        assertEquals("DKA2", String(encrypted.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals(sample, BackupManager.decryptJson(encrypted, "strong-passphrase-2026"))
    }

    @Test fun wrongPassphraseIsRejected() {
        val encrypted = BackupManager.encryptJson(sample, "strong-passphrase-2026")
        assertThrows(Exception::class.java) { BackupManager.decryptJson(encrypted, "different-passphrase") }
    }

    @Test fun corruptedBackupIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupManager.decryptJson(byteArrayOf(1, 2, 3), "strong-passphrase-2026")
        }
    }

    @Test fun shortPassphraseIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupManager.encryptJson(sample, "short")
        }
    }
}
