package com.dailykhata.app

data class ParsedUpiNotification(
    val amountPaise: Long,
    val direction: String,
    val counterparty: String
)

/** Conservative parser: only stores a counterparty when notification wording identifies one. */
object UpiNotificationParser {
    private val amountPattern = Regex(
        """(?:₹|INR\s?|Rs\.?\s?)([0-9,]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val incoming = Regex(
        """(received|credited|deposited|refund|added to|प्राप्त|जमा|मिले|वापस)""",
        RegexOption.IGNORE_CASE
    )
    private val hindiIncoming = Regex(
        """[\p{L}\p{M}][\p{L}\p{M} .'-]{1,48}\s+ने\s+आपको\s+(?:₹|रु?\.?\s*)?[0-9,]+\s*(?:भेजा|भेजे|दिए)"""
    )
    private val outgoing = Regex(
        """(sent|paid|debited|payment to|transferred|भेजा|भुगतान|कटा|भेजे)""",
        RegexOption.IGNORE_CASE
    )
    private val partyPatterns = listOf(
        Regex("""(?:received|credited|deposited)\s+(?:₹|INR\s?|Rs\.?\s?)?[0-9,.]+\s+(?:from|by)\s+([\p{L}\p{M}][\p{L}\p{M} .'-]{1,48})""", RegexOption.IGNORE_CASE),
        Regex("""([\p{L}\p{M}][\p{L}\p{M} .'-]{1,48})\s+(?:sent|transferred|paid)\s+(?:you|₹|INR|Rs)""", RegexOption.IGNORE_CASE),
        Regex("""([\p{L}\p{M}][\p{L}\p{M} .'-]{1,48})\s+ने\s+आपको\s+(?:₹|रु?\.?\s*)?[0-9,]+\s*(?:भेजा|भेजे|दिए)"""),
        Regex("""आपको\s+([\p{L}\p{M}][\p{L}\p{M} .'-]{1,48})\s+से\s+(?:₹|रु?\.?\s*)?[0-9,]+\s*(?:प्राप्त|मिले|जमा)""")
    )

    fun parse(texts: List<String>, paymentApp: String): ParsedUpiNotification? {
        val visibleText = texts.map(String::trim).filter(String::isNotEmpty).distinct().joinToString(" ")
        val match = amountPattern.find(visibleText) ?: return null
        val amount = match.groupValues[1].replace(",", "").toBigDecimalOrNull() ?: return null
        val paise = runCatching { amount.movePointRight(2).longValueExact() }.getOrNull() ?: return null
        if (paise <= 0L) return null

        val direction = when {
            incoming.containsMatchIn(visibleText) || hindiIncoming.containsMatchIn(visibleText) -> "IN"
            outgoing.containsMatchIn(visibleText) -> "OUT"
            else -> "UNKNOWN"
        }
        // Parse each notification field separately so an app title (e.g. "PhonePe")
        // cannot be accidentally prefixed to a payer name from the message body.
        val counterparty = texts.asSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .flatMap { field -> partyPatterns.asSequence().mapNotNull { pattern ->
                pattern.find(field)?.groupValues?.getOrNull(1)
            } }
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .firstOrNull { candidate ->
                candidate.isNotBlank() && !candidate.equals(paymentApp, ignoreCase = true)
            }.orEmpty().take(60)

        return ParsedUpiNotification(paise, direction, counterparty)
    }
}
