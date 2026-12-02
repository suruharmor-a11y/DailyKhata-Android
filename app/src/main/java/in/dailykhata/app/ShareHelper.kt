package com.dailykhata.app

import android.content.Context
import android.content.Intent

object ShareHelper {
    fun shareText(context: Context, title: String, message: String) {
        require(message.isNotBlank()) { "शेयर करने के लिए संदेश खाली नहीं हो सकता" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
