package com.dailykhata.app

import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareHelper {
    fun shareText(context: Context, title: String, message: String) {
        require(message.isNotBlank()) { "शेयर करने के लिए संदेश खाली नहीं हो सकता" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    // Each ledger direction has its own clear customer-facing acknowledgement.
    fun udharMessage(kind: String, party: String, amountPaise: Long, remainingPaise: Long, dateMillis: Long = System.currentTimeMillis()): String {
        val amount = "₹" + String.format(Locale.ROOT, "%.2f", amountPaise / 100.0)
        val remaining = "₹" + String.format(Locale.ROOT, "%.2f", remainingPaise / 100.0)
        val date = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date(dateMillis))
        return when (kind) {
            "UDHAR_GIVEN" -> "नमस्ते $party जी, आपको $amount उधार दिए गए हैं। अभी कुल बाकी राशि $remaining है।\nदिनांक: $date\n— DailyKhata"
            "UDHAR_TAKEN" -> "नमस्ते $party जी, मैंने आपसे $amount उधार लिए हैं। अभी मेरे द्वारा चुकाई जाने वाली कुल बाकी राशि $remaining है।\nदिनांक: $date\n— DailyKhata"
            "REPAYMENT_IN" -> "नमस्ते $party जी, आपके द्वारा दिए गए उधार में से $amount जमा प्राप्त हुए। अब बाकी राशि $remaining है।\nदिनांक: $date\n— DailyKhata"
            "REPAYMENT_OUT" -> "नमस्ते $party जी, आपसे लिए गए उधार में से $amount वापस जमा कर दिए हैं। अब बाकी राशि $remaining है।\nदिनांक: $date\n— DailyKhata"
            else -> "DailyKhata • $party • $amount • बाकी $remaining"
        }
    }

    fun udharMessageEnglish(kind: String, party: String, amountPaise: Long, remainingPaise: Long): String {
        val amount = "₹" + String.format(Locale.ROOT, "%.2f", amountPaise / 100.0)
        val remaining = "₹" + String.format(Locale.ROOT, "%.2f", remainingPaise / 100.0)
        val date = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val action = when (kind) {
            "UDHAR_GIVEN" -> "I have lent you $amount."
            "UDHAR_TAKEN" -> "I have borrowed $amount from you."
            "REPAYMENT_IN" -> "I have received a repayment of $amount from you."
            "REPAYMENT_OUT" -> "I have repaid $amount to you."
            else -> "A ledger entry of $amount has been recorded."
        }
        return "Hello $party, $action Outstanding balance: $remaining.\\nDate: $date\\n— DailyKhata"
    }

    fun shareUdharEnglish(context: Context, kind: String, party: String, amountPaise: Long, remainingPaise: Long) {
        shareText(context, "DailyKhata — WhatsApp / SMS (English)", udharMessageEnglish(kind, party, amountPaise, remainingPaise))
    }

    fun shareUdhar(context: Context, kind: String, party: String, amountPaise: Long, remainingPaise: Long) {
        val title = when (kind) {
            "UDHAR_GIVEN" -> "उधार दिया — WhatsApp / SMS"
            "UDHAR_TAKEN" -> "उधार लिया — WhatsApp / SMS"
            "REPAYMENT_IN" -> "उधार जमा हुआ — WhatsApp / SMS"
            else -> "लिया हुआ उधार जमा — WhatsApp / SMS"
        }
        shareText(context, title, udharMessage(kind, party, amountPaise, remainingPaise))
    }
}
