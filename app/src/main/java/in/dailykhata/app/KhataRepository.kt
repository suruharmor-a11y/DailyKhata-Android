package com.dailykhata.app

import androidx.room.withTransaction

/**
 * Enforces repayment invariants in a single SQLite transaction.
 * A repayment can never exceed the original udhar amount.
 */
class KhataRepository(private val database: KhataDatabase) {
    private val dao = database.dao()

    suspend fun createBackupSnapshot(): BackupSnapshot = database.withTransaction {
        BackupSnapshot(
            transactions = dao.all(),
            parties = dao.allParties(),
            udharRecords = dao.allUdhar(),
            repayments = dao.allRepayments(),
            upiReviews = dao.allUpiReviews(),
            settings = dao.allSettings()
        )
    }

    suspend fun restoreBackupSnapshot(snapshot: BackupSnapshot) {
        snapshot.validate()
        database.withTransaction {
            dao.clearRepayments()
            dao.clearUdhar()
            dao.clearParties()
            dao.clearTransactions()
            dao.clearUpiReviews()
            dao.clearSettings()
            if (snapshot.parties.isNotEmpty()) dao.insertParties(snapshot.parties)
            if (snapshot.transactions.isNotEmpty()) {
                val normalizedTransactions = snapshot.transactions.map {
                    it.copy(
                        transactionStatus = it.transactionStatus ?: "SUCCESS",
                        source = it.source ?: "MANUAL"
                    )
                }
                dao.insertTransactions(normalizedTransactions)
            }
            if (snapshot.udharRecords.isNotEmpty()) dao.insertUdharRecords(snapshot.udharRecords)
            if (snapshot.repayments.isNotEmpty()) dao.insertRepayments(snapshot.repayments)
            if (snapshot.upiReviews.isNotEmpty()) dao.insertUpiReviews(snapshot.upiReviews)
            if (snapshot.settings.isNotEmpty()) dao.insertSettings(snapshot.settings)
        }
    }

    suspend fun recordInternalTransfer(
        fromAccount: String,
        toAccount: String,
        amountPaise: Long,
        reference: String? = null,
        note: String = "",
        at: Long = System.currentTimeMillis()
    ): String {
        val supported = setOf("CASH", "UPI", "GOOGLE_PAY", "PHONEPE", "PAYTM", "BHIM", "BANK_TRANSFER", "OTHER")
        require(fromAccount in supported && toAccount in supported) { "खाता माध्यम अमान्य है" }
        require(fromAccount != toAccount) { "स्रोत और गंतव्य खाता अलग होने चाहिए" }
        require(amountPaise > 0L) { "राशि शून्य से अधिक होनी चाहिए" }
        val groupId = java.util.UUID.randomUUID().toString()
        database.withTransaction {
            val outId = dao.insert(KhataTransaction(
                amountPaise = amountPaise, kind = "TRANSFER_OUT", paymentMode = fromAccount,
                note = note.trim(), createdAt = at, fingerprint = "TRANSFER:$groupId:OUT",
                reference = reference?.trim()?.ifBlank { null }, source = "INTERNAL_TRANSFER",
                transferGroupId = groupId
            ))
            val inId = dao.insert(KhataTransaction(
                amountPaise = amountPaise, kind = "TRANSFER_IN", paymentMode = toAccount,
                note = note.trim(), createdAt = at, fingerprint = "TRANSFER:$groupId:IN",
                reference = reference?.trim()?.ifBlank { null }, source = "INTERNAL_TRANSFER",
                transferGroupId = groupId
            ))
            require(outId > 0L && inId > 0L) { "आंतरिक ट्रांसफर सेव नहीं हुआ" }
        }
        return groupId
    }

    suspend fun addParty(name: String, mobile: String = "", notes: String = ""): Long {
        require(name.isNotBlank()) { "पार्टी का नाम जरूरी है" }
        return dao.insertParty(Party(name = name.trim(), mobile = mobile.trim(), notes = notes.trim()))
    }

    suspend fun updateParty(party: Party, name: String, mobile: String, notes: String) {
        require(name.isNotBlank()) { "पार्टी का नाम जरूरी है" }
        dao.updateParty(party.copy(name = name.trim(), mobile = mobile.trim(), notes = notes.trim()))
    }

    suspend fun addUdhar(partyId: Long, kind: String, amountPaise: Long, dueAt: Long? = null, note: String = ""): Long {
        require(kind == "UDHAR_GIVEN" || kind == "UDHAR_TAKEN") { "उधार का प्रकार अमान्य है" }
        require(amountPaise > 0L) { "राशि शून्य से अधिक होनी चाहिए" }
        require(dao.party(partyId) != null) { "पार्टी नहीं मिली" }
        return dao.insertUdhar(UdharRecord(partyId = partyId, kind = kind, amountPaise = amountPaise, dueAt = dueAt, note = note.trim()))
    }

    suspend fun addRepayment(udharId: Long, amountPaise: Long, paymentMode: String, note: String = "", paidAt: Long = System.currentTimeMillis()): Long {
        require(amountPaise > 0L) { "राशि शून्य से अधिक होनी चाहिए" }
        return database.withTransaction {
            val record = requireNotNull(dao.udhar(udharId)) { "उधार रिकॉर्ड नहीं मिला" }
            val paid = dao.repaidAmount(udharId)
            val next = Math.addExact(paid, amountPaise)
            require(next <= record.amountPaise) { "भुगतान मूल उधार से अधिक नहीं हो सकता" }
            val id = dao.insertRepayment(Repayment(udharId = udharId, amountPaise = amountPaise, paymentMode = paymentMode, note = note, paidAt = paidAt))
            require(id > 0L) { "भुगतान सेव नहीं हुआ" }
            dao.updateUdhar(record.copy(status = status(next, record.amountPaise)))
            id
        }
    }

    suspend fun editRepayment(repaymentId: Long, amountPaise: Long, paymentMode: String, note: String) {
        require(amountPaise > 0L) { "राशि शून्य से अधिक होनी चाहिए" }
        database.withTransaction {
            val old = requireNotNull(dao.repayment(repaymentId)) { "भुगतान रिकॉर्ड नहीं मिला" }
            val record = requireNotNull(dao.udhar(old.udharId)) { "मूल उधार रिकॉर्ड नहीं मिला" }
            val paidWithoutOld = Math.subtractExact(dao.repaidAmount(old.udharId), old.amountPaise)
            val next = Math.addExact(paidWithoutOld, amountPaise)
            require(next <= record.amountPaise) { "भुगतान मूल उधार से अधिक नहीं हो सकता" }
            dao.updateRepayment(old.copy(amountPaise = amountPaise, paymentMode = paymentMode, note = note))
            dao.updateUdhar(record.copy(status = status(next, record.amountPaise)))
        }
    }

    suspend fun deleteRepayment(repaymentId: Long) {
        database.withTransaction {
            val old = requireNotNull(dao.repayment(repaymentId)) { "भुगतान रिकॉर्ड नहीं मिला" }
            val record = requireNotNull(dao.udhar(old.udharId)) { "मूल उधार रिकॉर्ड नहीं मिला" }
            dao.deleteRepayment(old)
            val remainingPaid = Math.subtractExact(dao.repaidAmount(old.udharId), 0L)
            dao.updateUdhar(record.copy(status = status(remainingPaid, record.amountPaise)))
        }
    }

    suspend fun approveUpiReview(reviewId: Long, transactionKind: String, correctedAmountPaise: Long? = null, correctedCounterparty: String? = null) {
        require(transactionKind == "INCOME" || transactionKind == "EXPENSE") { "लेन-देन का प्रकार चुनें" }
        database.withTransaction {
            val review = requireNotNull(dao.upiReview(reviewId)) { "UPI समीक्षा नहीं मिली" }
            require(review.status == "PENDING") { "यह UPI समीक्षा पहले ही निपटाई जा चुकी है" }
            val finalAmount = correctedAmountPaise ?: review.amountPaise
            require(finalAmount > 0L) { "राशि शून्य से अधिक होनी चाहिए" }
            val finalCounterparty = correctedCounterparty?.trim() ?: review.counterparty
            val inserted = dao.insert(KhataTransaction(
                amountPaise = finalAmount,
                kind = transactionKind,
                paymentMode = "UPI",
                party = finalCounterparty,
                note = "UPI पुष्टि: ${review.paymentApp}",
                createdAt = review.createdAt,
                fingerprint = "UPI:${review.fingerprint}"
            ))
            require(inserted > 0L) { "यह UPI लेन-देन पहले से मौजूद है" }
            dao.updateUpiReview(review.copy(amountPaise = finalAmount, counterparty = finalCounterparty, direction = transactionKind, status = "APPROVED"))
        }
    }

    suspend fun rejectUpiReview(reviewId: Long) {
        database.withTransaction {
            val review = requireNotNull(dao.upiReview(reviewId)) { "UPI समीक्षा नहीं मिली" }
            if (review.status == "PENDING") dao.updateUpiReview(review.copy(status = "REJECTED"))
        }
    }

    private fun status(paid: Long, principal: Long): String = RepaymentMath.status(principal, paid)
}
