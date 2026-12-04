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
                engine.language = Locale.getDefault()
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) { engine.shutdown() }
                    override fun onError(utteranceId: String?) { engine.shutdown() }
                })
                engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
            } else {
                engine.shutdown()
            }
        }
    }
}
