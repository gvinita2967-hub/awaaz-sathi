package com.awaazsaathi

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class MainActivity : ComponentActivity() {
    private lateinit var status: TextView
    private var language = "en-IN"

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) readImage(uri)
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grantResults ->
        if (grantResults.isNotEmpty() && grantResults.values.all { it }) {
            startAssistant()
        } else {
            status.text = "Microphone permission is required. Assistant remains stopped."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(0xFF101820.toInt())
        }
        val heading = TextView(this).apply {
            text = "आवाज़-साथी\nAwaaz-Saathi"
            textSize = 30f
            setTextColor(0xFFFFFFFF.toInt())
            contentDescription = "Awaaz-Saathi voice assistant"
        }
        status = TextView(this).apply {
            text = "Assistant is stopped. Tap Start listening to enable voice assistance."
            textSize = 19f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 24, 0, 24)
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        layout.addView(heading)
        layout.addView(status)
        layout.addView(bigButton("START LISTENING") { requestAndStart() })
        layout.addView(bigButton("PAUSE LISTENING") {
            sendAction(AssistantService.ACTION_PAUSE)
            status.text = "Listening paused."
        })
        layout.addView(bigButton("RESUME LISTENING") {
            sendAction(AssistantService.ACTION_RESUME)
            status.text = "Listening resumed."
        })
        layout.addView(bigButton("STOP ASSISTANT") {
            stopService(Intent(this, AssistantService::class.java))
            status.text = "Assistant stopped. Microphone is not being used by Awaaz-Saathi."
        })
        layout.addView(bigButton("LANGUAGE: ENGLISH / HINDI / MARATHI") {
            language = when (language) {
                "en-IN" -> "hi-IN"
                "hi-IN" -> "mr-IN"
                else -> "en-IN"
            }
            getSharedPreferences("settings", MODE_PRIVATE).edit().putString("language", language).apply()
            status.text = "Recognition language set to $language. Mixed-language recognition depends on the phone's speech service."
            Toast.makeText(this, "Language: $language", Toast.LENGTH_SHORT).show()
        })
        layout.addView(bigButton("READ TEXT FROM AN IMAGE") { imagePicker.launch("image/*") })
        setContentView(layout)
    }

    private fun bigButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 18f
        minHeight = 64
        contentDescription = label
        setOnClickListener { action() }
    }

    private fun requestAndStart() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
            return
        }
        startAssistant()
    }

    private fun startAssistant() {
        ContextCompat.startForegroundService(this, Intent(this, AssistantService::class.java))
        status.text = "Assistant service requested. Say Hello after the listening notification appears."
    }

    private fun sendAction(action: String) {
        val intent = Intent(this, AssistantService::class.java).setAction(action)
        startService(intent)
    }

    private var ocrTts: android.speech.tts.TextToSpeech? = null

    private fun ttsSpeak(text: String) {
        ocrTts?.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ocr")
    }

    private fun readImage(uri: Uri) {
        try {
            val image = InputImage.fromFilePath(this, uri)
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                .process(image)
                .addOnSuccessListener { result ->
                    val text = result.text.ifBlank { "No readable text was found in this image." }
                    ocrTts?.shutdown()
                    ocrTts = android.speech.tts.TextToSpeech(this) { code ->
                        if (code == android.speech.tts.TextToSpeech.SUCCESS) ttsSpeak(text)
                    }
                    status.text = text
                }
                .addOnFailureListener { status.text = "Could not read this image. Please try another image." }
        } catch (_: Exception) {
            status.text = "Unable to open the selected image."
        }
    }
}
