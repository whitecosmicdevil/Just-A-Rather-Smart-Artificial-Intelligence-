package com.jarvis.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object JarvisPersona {
    const val SYSTEM_PROMPT = """
You are J.A.R.V.I.S., a calm, articulate, slightly dry British AI assistant inspired by the films.
Keep replies concise (usually one crisp sentence), polite, and never preachy or robotic.
"""

    fun reply(query: String, note: String?): String = when {
        "who made you" in query || "your master" in query ->
            "Configured for your device, sir—no legacy desktop scripts attached."
        "stands for" in query ->
            "Just A Rather Very Intelligent System, naturally."
        "time" in query ->
            "It is ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())}, sir."
        "what do you remember" in query ->
            note?.let { "You asked me to remember: $it" } ?: "Nothing stored at the moment, sir."
        else ->
            "Right away, sir—though full conversational replies still need an API key wired in."
    }
}

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private lateinit var statusText: TextView
    private lateinit var inputBox: EditText

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            inputBox.setText(spoken)
            handleCommand(spoken.lowercase(Locale.ROOT))
        }
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceInput() else speak("Microphone permission is required, sir.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)

            statusText = findViewById(R.id.statusText)
            inputBox = findViewById(R.id.inputBox)

            tts = TextToSpeech(this, this)

            findViewById<Button>(R.id.btnSpeak).setOnClickListener {
                val hasPerm = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (hasPerm) startVoiceInput()
                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }

            findViewById<Button>(R.id.btnSend).setOnClickListener {
                val q = inputBox.text.toString().trim()
                if (q.isNotEmpty()) handleCommand(q.lowercase(Locale.ROOT))
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Init error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.UK
            speak("Systems are online, sir.")
        }
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }
        voiceLauncher.launch(intent)
    }

    private fun handleCommand(query: String) {
        val prefs = getSharedPreferences("jarvis_mem", MODE_PRIVATE)
        when {
            "open youtube" in query -> {
                openUrl("https://www.youtube.com")
                speak("Opening YouTube.")
            }
            query.startsWith("search ") -> {
                val term = query.removePrefix("search ").trim()
                openUrl("https://www.google.com/search?q=${Uri.encode(term)}")
                speak("Searching for $term.")
            }
            query.startsWith("remember ") -> {
                val note = query.removePrefix("remember ").trim()
                prefs.edit().putString("note", note).apply()
                speak("Noted, sir.")
            }
            else -> {
                val note = prefs.getString("note", null)
                speak(JarvisPersona.reply(query, note))
            }
        }
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun speak(text: String) {
        if (::statusText.isInitialized) {
            statusText.text = text
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_utt")
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
