package com.dailykhata.app

data class BackupSnapshot(
    val backupVersion: Int = 1,
    val databaseVersion: Int = 4,
    val createdAt: Long = System.currentTimeMillis(),
    val transactions: List<KhataTransaction>,
    val parties: List<Party>,
    val udharRecords: List<UdharRecord>,
    val repayments: List<Repayment>,
    val upiReviews: List<UpiReview>,
    val settings: List<AppSetting>
) {
    fun validate() {
        require(backupVersion == 1) { "बैकअप वर्जन समर्थित नहीं है" }
        require(databaseVersion in 1..4) { "Database वर्जन समर्थित नहीं है" }
        requireUnique(transactions.map { it.id }, "Transaction")
        requireUnique(parties.map { it.id }, "Party")
        requireUnique(udharRecords.map { it.id }, "Udhar")
        requireUnique(repayments.map { it.id }, "Repayment")
        requireUnique(upiReviews.map { it.id }, "UPI Review")
        requireUnique(settings.map { it.key }, "Setting")
        require(transactions.all { it.amountPaise > 0L && it.kind.isNotBlank() && it.paymentMode.isNotBlank() && (it.transactionStatus == null || it.transactionStatus in setOf("SUCCESS", "PENDING", "FAILED")) }) { "Transaction डेटा अमान्य है" }
        require(parties.all { it.name.isNotBlank() }) { "Party नाम अमान्य है" }
        require(udharRecords.all { it.amountPaise > 0L && it.kind in setOf("UDHAR_GIVEN", "UDHAR_TAKEN") && parties.any { p -> p.id == it.partyId } }) { "Udhar डेटा या Party Link अमान्य है" }
        require(repayments.all { it.amountPaise > 0L && udharRecords.any { u -> u.id == it.udharId } }) { "Repayment Link अमान्य है" }
        udharRecords.forEach { record ->
            val paid = repayments.filter { it.udharId == record.id }.fold(0L) { total, repayment -> Math.addExact(total, repayment.amountPaise) }
            require(paid <= record.amountPaise) { "Repayment मूल उधार से अधिक है" }
        }
        require(upiReviews.all { it.fingerprint.isNotBlank() && it.amountPaise > 0L }) { "UPI Review डेटा अमान्य है" }
    }

    private fun requireUnique(values: List<Any>, label: String) {
        require(values.size == values.toSet().size) { "$label ID Duplicate है" }
    }
}
