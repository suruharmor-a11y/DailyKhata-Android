package com.dailykhata.app

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

object TransactionSpeech {
    fun speak(context: Context, message: String) {
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val hindi = Locale("hi", "IN")
                val hindiStatus = engine.setLanguage(hindi)
                if (hindiStatus == TextToSpeech.LANG_MISSING_DATA ||
                    hindiStatus == TextToSpeech.LANG_NOT_SUPPORTED
                ) engine.language = Locale.getDefault()
                engine.setSpeechRate(1.0f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) { engine.shutdown() }
                    override fun onError(utteranceId: String?) { engine.shutdown() }
                })
                engine.speak(message, TextToSpeech.QUEUE_ADD, null, UUID.randomUUID().toString())
            } else engine.shutdown()
        }
    }
}
