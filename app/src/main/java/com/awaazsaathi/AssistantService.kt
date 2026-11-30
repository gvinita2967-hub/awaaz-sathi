package com.awaazsaathi

import android.app.*
import android.content.*
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.util.Locale

class AssistantService : Service(), TextToSpeech.OnInitListener {
    companion object {
        const val ACTION_PAUSE = "com.awaazsaathi.PAUSE"
        const val ACTION_RESUME = "com.awaazsaathi.RESUME"
        private const val CHANNEL = "awaaz_listening"
        private const val NOTIFICATION_ID = 42
        private const val STATE_WAKE = 0
        private const val STATE_COMMAND = 1
        @JvmStatic external fun classifyCommand(text: String): Int
        init { System.loadLibrary("awaaz_engine") }
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())
    private var paused = false
    private var state = STATE_WAKE
    private var initialized = false
    private var serviceActive = false
    private var language = "en-IN"

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        tts = TextToSpeech(this, this)
        language = getSharedPreferences("settings", MODE_PRIVATE).getString("language", "en-IN") ?: "en-IN"
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "STOP" -> { stopSelf(); return START_NOT_STICKY }
            ACTION_PAUSE -> { paused = true; speak("Listening paused.") }
            ACTION_RESUME -> { paused = false; speak("Listening resumed."); beginRecognition() }
            else -> {
                if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startAsForeground()
                serviceActive = true
                paused = false
                beginRecognition()
            }
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val stopIntent = PendingIntent.getService(
            this, 2, Intent(this, AssistantService::class.java).setAction("STOP"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Awaaz-Saathi is listening")
            .setContentText("Wake-word listening is enabled. Say Hello, or stop from this notification.")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .build()
        if (Build.VERSION.SDK_INT >= 30) {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "Voice assistant", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onInit(status: Int) {
        initialized = status == TextToSpeech.SUCCESS
        if (initialized) {
            tts?.language = Locale.forLanguageTag(language)
            // TextToSpeech initializes asynchronously. If the service was already
            // started, begin listening now instead of silently waiting forever.
            if (serviceActive && !paused) beginRecognition()
        } else {
            android.util.Log.e("AwaazSaathi", "TextToSpeech initialization failed: $status")
        }
    }

    private fun beginRecognition() {
        if (paused || !initialized) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak("Speech recognition is unavailable on this phone.")
            return
        }
        try {
            if (recognizer == null) {
                // Prefer the phone's configured speech service for reliability.
                // On-device recognizers may be present but lack the selected language pack.
                recognizer = SpeechRecognizer.createSpeechRecognizer(this)

                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) {
                        android.util.Log.e("AwaazSaathi", "Speech recognition error: $error")
                        // Recreate after busy/client failures; retry other transient errors.
                        if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                            error == SpeechRecognizer.ERROR_CLIENT) {
                            try { recognizer?.destroy() } catch (_: Exception) {}
                            recognizer = null
                        }
                        scheduleListen(if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) 500 else 1200)
                    }
                    override fun onResults(results: Bundle?) {
                        val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        handleRecognizedText(phrase)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            scheduleListen(1500)
        }
    }

    private fun handleRecognizedText(text: String) {
        if (text.isBlank()) { scheduleListen(500); return }
        val normalized = text.lowercase(Locale.ROOT)
        if (state == STATE_WAKE) {
            if (normalized.contains("hello") || normalized.contains("हेलो") || normalized.contains("हॅलो")) {
                state = STATE_COMMAND
                speak("Hello! I am Awaaz-Saathi. How can I help you?")
            } else scheduleListen(300)
            return
        }
        val action = classifyCommand(text)
        when (action) {
            1 -> { launchPackage("com.google.android.youtube"); finishCommand("YouTube is now open.") }
            2 -> { launchWebSearch(text); finishCommand("I have opened your Google search.") }
            3 -> finishCommand("The time is ${java.text.SimpleDateFormat("h:mm a", Locale.getDefault()).format(java.util.Date())}.")
            4 -> finishCommand("Today is ${java.text.SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(java.util.Date())}.")
            5 -> { paused = true; speak("Listening paused. Resume me from the app or notification.") }
            6 -> { finishCommand("Okay. I am returning to wake-word mode.") }
            7 -> { stopSelf(); }
            else -> {
                if (normalized.contains("open whatsapp")) {
                    launchPackage("com.whatsapp"); finishCommand("WhatsApp is now open.")
                } else if (normalized.contains("open maps") || normalized.contains("open google maps")) {
                    launchPackage("com.google.android.apps.maps"); finishCommand("Maps is now open.")
                } else if (normalized.contains("open chrome")) {
                    launchPackage("com.android.chrome"); finishCommand("Chrome is now open.")
                } else {
                    speak("I heard: $text. I could not safely identify that command. Please repeat.")
                }
            }
        }
    }

    private fun finishCommand(message: String) {
        state = STATE_WAKE
        speak(message)
    }

    private fun launchPackage(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
        } else speak("That application is not installed.")
    }

    private fun launchWebSearch(text: String) {
        val query = text.replace(Regex("(?i)search( for)?|google|please"), "").trim()
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", query.ifBlank { text })
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(intent) } catch (_: Exception) {
            val web = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" +
                android.net.Uri.encode(query.ifBlank { text }))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(web)
        }
    }

    private fun speak(message: String) {
        if (!initialized) { scheduleListen(1000); return }
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "awaaz_reply")
        handler.postDelayed({ if (!paused) beginRecognition() }, 1800)
    }

    private fun scheduleListen(delay: Long) {
        if (!paused) handler.postDelayed({ beginRecognition() }, delay)
    }

    override fun onTaskRemoved(rootIntent: Intent?) { super.onTaskRemoved(rootIntent) }

    override fun onDestroy() {
        serviceActive = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
