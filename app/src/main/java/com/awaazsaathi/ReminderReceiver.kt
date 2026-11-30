package com.awaazsaathi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import java.util.Locale

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val message = intent.getStringExtra("message") ?: "You have a reminder."
        val engine = TextToSpeech(context) { result ->
            if (result == TextToSpeech.SUCCESS) {
                enginePlaceholder(context, message)
            }
        }
    }

    private fun enginePlaceholder(context: Context, message: String) {
        val tts = TextToSpeech(context) {}
        tts.language = Locale.getDefault()
        tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "awaaz_reminder")
    }
}
