package com.dailykhata.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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

    /** Opens WhatsApp with a ready-to-send message; the user must tap Send. */
    fun shareUdhar(context: Context, kind: String, party: String, amountPaise: Long, remainingPaise: Long, mobile: String = "") {
        val title = when (kind) {
            "UDHAR_GIVEN" -> "उधार दिया — WhatsApp / SMS"
            "UDHAR_TAKEN" -> "उधार लिया — WhatsApp / SMS"
            "REPAYMENT_IN" -> "उधार जमा हुआ — WhatsApp / SMS"
            else -> "लिया हुआ उधार जमा — WhatsApp / SMS"
        }
        val message = udharMessage(kind, party, amountPaise, remainingPaise)
        val digits = mobile.filter(Char::isDigit)
        val phone = when {
            digits.length == 10 -> "91$digits"
            digits.length == 12 && digits.startsWith("91") -> digits
            digits.length == 11 && digits.startsWith("0") -> "91" + digits.drop(1)
            else -> ""
        }
        if (phone.isNotBlank()) {
            val whatsapp = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + phone + "?text=" + Uri.encode(message)))
            try {
                context.startActivity(whatsapp)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall back to Android share sheet.
            } catch (_: SecurityException) {
                // Fall back to Android share sheet.
            }
        }
        shareText(context, title, message)
    }
}
