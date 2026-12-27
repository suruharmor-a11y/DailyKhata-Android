package com.dailykhata.app

/**
 * Converts a short Hindi/Hinglish phrase into a pre-filled transaction.
 * This is a draft only; the user reviews and taps Save in EntryDialog.
 */
object VoiceCommandParser {
    fun parse(raw: String): KhataTransaction? {
        val spoken = raw.trim()
        if (spoken.isBlank()) return null
        val amountMatch = Regex("""(?:₹|रुपये?|रूपये?)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
            .find(spoken) ?: return null
        val amount = MoneyInput.parsePaise(amountMatch.groupValues[1].replace(",", "")) ?: return null
        if (amount <= 0L) return null

        val lower = spoken.lowercase()
        val kind = when {
            listOf("उधार दिया", "उधार दे दिया", "उधार दिए", "udhar diya").any(lower::contains) -> "UDHAR_GIVEN"
            listOf("उधार लिया", "उधार ले लिया", "udhar liya").any(lower::contains) -> "UDHAR_TAKEN"
            (lower.startsWith("मैंने") || lower.startsWith("maine")) && listOf("भुगतान किया", "पेमेंट किया", "जमा किया", "वापस किया").any(lower::contains) -> "REPAYMENT_OUT"
            lower.contains("ने") && listOf("भुगतान किया", "पेमेंट किया", "जमा किया", "वापस किया").any(lower::contains) -> "REPAYMENT_IN"
            listOf("खर्च", "खरीदा", "पेमेंट किया", "भुगतान किया", "expense").any(lower::contains) -> "EXPENSE"
            listOf("आय", "कमाई", "बिक्री", "प्राप्त हुआ", "मिला", "income", "sale").any(lower::contains) -> "INCOME"
            else -> return null
        }
        val cleaned = spoken
            .replace(amountMatch.value, " ")
            .replace(Regex("""(?i)आज|रुपये?|रूपये?|का|की|को|ने|मुझे|मैंने|जोड़ो|जोड़ना|दर्ज करो|सेव करो|खर्च|खरीदा|पेमेंट किया|भुगतान किया|उधार दिया|उधार दे दिया|उधार दिए|उधार लिया|उधार ले लिया|भुगतान किया|पेमेंट किया|जमा किया|वापस किया|आय|कमाई|बिक्री|प्राप्त हुआ|मिला|udhar diya|udhar liya|expense|income|sale"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return KhataTransaction(
            amountPaise = amount,
            kind = kind,
            paymentMode = "CASH",
            party = if (kind.startsWith("UDHAR") || kind.startsWith("REPAYMENT")) cleaned else "",
            note = spoken,
            category = if (kind == "EXPENSE") "VOICE_EXPENSE" else if (kind == "REPAYMENT_IN" || kind == "REPAYMENT_OUT") "VOICE_REPAYMENT" else "VOICE_ENTRY",
            fingerprint = java.util.UUID.randomUUID().toString()
        )
    }
}
