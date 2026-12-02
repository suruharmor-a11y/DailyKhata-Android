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
    @Test fun completeSnapshotBackupRoundTripsWithRelations() {
        val party = Party(id = 7, name = "राम", mobile = "9876543210")
        val udhar = UdharRecord(id = 9, partyId = 7, kind = "UDHAR_GIVEN", amountPaise = 5000)
        val snapshot = BackupSnapshot(
            transactions = sample,
            parties = listOf(party),
            udharRecords = listOf(udhar),
            repayments = listOf(Repayment(id = 11, udharId = 9, amountPaise = 1200)),
            upiReviews = listOf(UpiReview(id = 12, fingerprint = "fp", amountPaise = 1000)),
            settings = listOf(AppSetting("currency", "INR"))
        )
        val bytes = BackupManager.encryptSnapshot(snapshot, "strong-passphrase-2026")
        val restored = BackupManager.decryptSnapshot(bytes, "strong-passphrase-2026")
        assertEquals(snapshot, restored)
    }

    @Test fun snapshotRejectsRepaymentWithoutParentUdhar() {
        val snapshot = BackupSnapshot(
            transactions = emptyList(),
            parties = emptyList(),
            udharRecords = emptyList(),
            repayments = listOf(Repayment(id = 1, udharId = 99, amountPaise = 100)),
            upiReviews = emptyList(),
            settings = emptyList()
        )
        assertThrows(IllegalArgumentException::class.java) { snapshot.validate() }
    }

}
