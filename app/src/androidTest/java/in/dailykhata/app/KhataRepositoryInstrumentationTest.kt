package com.dailykhata.app

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KhataRepositoryInstrumentationTest {
    private lateinit var database: KhataDatabase
    private lateinit var dao: KhataDao
    private lateinit var repository: KhataRepository

    @Before fun setUp() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, KhataDatabase::class.java).allowMainThreadQueries().build()
        dao = database.dao()
        repository = KhataRepository(database)
    }

    @After fun tearDown() { database.close() }

    @Test fun overpaymentAndNegativeRepaymentAreRejectedWithoutChangingBalance() = runBlocking {
        val party = repository.addParty("सीमा")
        val debt = repository.addUdhar(party, "UDHAR_GIVEN", 10_000L)
        repository.addRepayment(debt, 4_000L, "CASH")
        assertTrue(fails { repository.addRepayment(debt, 6_001L, "CASH") } is IllegalArgumentException)
        assertTrue(fails { repository.addRepayment(debt, -1L, "CASH") } is IllegalArgumentException)
        assertEquals(4_000L, dao.repaidAmount(debt))
        assertEquals("PARTIAL", dao.udhar(debt)?.status)
    }

    @Test fun editRepaymentCannotCreateOverpaymentAndPreservesOriginal() = runBlocking {
        val party = repository.addParty("मोहन")
        val debt = repository.addUdhar(party, "UDHAR_TAKEN", 8_000L)
        val repayment = repository.addRepayment(debt, 3_000L, "CASH")
        assertTrue(fails { repository.editRepayment(repayment, 8_001L, "CASH", "गलत बदलाव") } is IllegalArgumentException)
        assertEquals(3_000L, dao.repaidAmount(debt))
        assertEquals("PARTIAL", dao.udhar(debt)?.status)
    }

    @Test fun deletingRepaymentRestoresPendingStatus() = runBlocking {
        val party = repository.addParty("अजय")
        val debt = repository.addUdhar(party, "UDHAR_GIVEN", 5_000L)
        val repayment = repository.addRepayment(debt, 5_000L, "CASH")
        assertEquals("COMPLETED", dao.udhar(debt)?.status)
        repository.deleteRepayment(repayment)
        assertEquals(0L, dao.repaidAmount(debt))
        assertEquals("PENDING", dao.udhar(debt)?.status)
    }

    @Test fun internalTransferCreatesBalancedPairedRowsAtomically() = runBlocking {
        val group = repository.recordInternalTransfer("CASH", "BANK_TRANSFER", 25_000L, "UTR-TRANSFER", "दुकान में जमा")
        val rows = dao.all()
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.transferGroupId == group })
        assertEquals(25_000L, MoneyMath.balance(rows.filter { it.paymentMode == "BANK_TRANSFER" }))
        assertEquals(-25_000L, MoneyMath.balance(rows.filter { it.paymentMode == "CASH" }))
        assertEquals(0L, MoneyMath.balance(rows))
        assertEquals(1, rows.count { it.reference == "UTR-TRANSFER" })
    }

    @Test fun internalTransferRejectsSameAccountAndInvalidAmounts() = runBlocking {
        assertTrue(fails { repository.recordInternalTransfer("CASH", "CASH", 100L) } is IllegalArgumentException)
        assertTrue(fails { repository.recordInternalTransfer("CASH", "BANK_TRANSFER", 0L) } is IllegalArgumentException)
        assertTrue(dao.all().isEmpty())
    }

    @Test fun duplicateUtrReferenceDoesNotCreateSecondEntry() = runBlocking {
        val first = KhataTransaction(amountPaise = 1_250L, kind = "INCOME", paymentMode = "UPI", reference = "UTR-UNIQUE-1")
        assertTrue(dao.insert(first) > 0L)
        assertEquals(-1L, dao.insert(first.copy(id = 0L, amountPaise = 9_999L, fingerprint = "different")))
        assertEquals(1, dao.all().size)
    }

    @Test fun duplicateTransactionFingerprintDoesNotCreateSecondEntry() = runBlocking {
        val first = KhataTransaction(amountPaise = 1_250L, kind = "INCOME", paymentMode = "CASH", fingerprint = "same-fingerprint")
        assertTrue(dao.insert(first) > 0L)
        assertEquals(-1L, dao.insert(first.copy(id = 0L, amountPaise = 9_999L)))
        assertEquals(1, dao.all().size)
        assertEquals(1_250L, dao.all().single().amountPaise)
    }

    @Test fun legacyV3BackupRestoresNewTransactionDefaults() = runBlocking {
        val legacy = BackupSnapshot(
            databaseVersion = 3,
            transactions = listOf(KhataTransaction(
                id = 71L, amountPaise = 2_500L, kind = "INCOME", paymentMode = "CASH",
                fingerprint = "legacy-backup-row"
            ).copy(transactionStatus = null, source = null)),
            parties = emptyList(), udharRecords = emptyList(), repayments = emptyList(),
            upiReviews = emptyList(), settings = emptyList()
        )
        repository.restoreBackupSnapshot(legacy)
        val restored = dao.all().single()
        assertEquals("SUCCESS", restored.transactionStatus)
        assertEquals("MANUAL", restored.source)
        assertEquals(2_500L, restored.amountPaise)
    }

    @Test fun restoreFailureRollsBackAndPreservesExistingData() = runBlocking {
        val original = KhataTransaction(id = 100L, amountPaise = 7_500L, kind = "INCOME", paymentMode = "CASH", party = "मौजूदा रिकॉर्ड", fingerprint = "original-fingerprint")
        dao.insert(original)
        val invalid = BackupSnapshot(
            transactions = listOf(
                KhataTransaction(id = 1L, amountPaise = 100L, kind = "INCOME", paymentMode = "CASH", fingerprint = "duplicate-fp"),
                KhataTransaction(id = 2L, amountPaise = 200L, kind = "EXPENSE", paymentMode = "CASH", fingerprint = "duplicate-fp")
            ),
            parties = emptyList(), udharRecords = emptyList(), repayments = emptyList(), upiReviews = emptyList(), settings = emptyList()
        )
        assertTrue(fails { repository.restoreBackupSnapshot(invalid) } != null)
        assertEquals(listOf(original), dao.all())
    }

    @Test fun upiReviewRequiresExplicitApprovalBeforeLedgerEntry() = runBlocking {
        val review = dao.insertUpiReview(UpiReview(fingerprint = "upi-review-fingerprint", amountPaise = 2_500L, paymentApp = "PhonePe"))
        assertTrue(review > 0L)
        assertTrue(dao.all().isEmpty())
        repository.approveUpiReview(review, "INCOME")
        assertEquals(1, dao.all().size)
        assertEquals("APPROVED", dao.upiReview(review)?.status)
        assertTrue(fails { repository.approveUpiReview(review, "INCOME") } is IllegalArgumentException)
        assertEquals(1, dao.all().size)
    }

    private suspend fun fails(block: suspend () -> Unit): Throwable? = try { block(); null } catch (error: Throwable) { error }
}
