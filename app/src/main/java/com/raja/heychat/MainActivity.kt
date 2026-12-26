package com.raja.heychat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

// Hey Chat v0.1: bolo "<naam> ko call karo", app confirm poochta hai, phir call lagta hai.
class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var status: TextView
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null
    private var pendingNumber: String? = null
    private var pendingName: String? = null
    private var waitingForYes = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }
        status = TextView(this).apply { textSize = 20f; text = "Hey Chat taiyaar hai" }
        val button = Button(this).apply { text = "Bolo"; textSize = 22f; setOnClickListener { listen() } }
        layout.addView(status); layout.addView(button)
        setContentView(layout)
        tts = TextToSpeech(this, this)
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE),
            1
        )
    }

    override fun onInit(s: Int) { tts.language = Locale("hi", "IN") }

    private fun say(text: String) {
        status.text = text
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u")
    }

    private fun listen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            say("Pehle mic ki ijaazat dijiye"); return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(r: Bundle?) {
                    val t = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                    handle(t)
                }
                override fun onError(e: Int) { say("Samajh nahi aaya, dobara bolo") }
                override fun onReadyForSpeech(p: Bundle?) { status.text = "Sun raha hoon..." }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(p: Bundle?) {}
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            })
        }
    }

    private fun handle(text: String) {
        val t = text.lowercase(Locale.ROOT)
        if (waitingForYes) {
            waitingForYes = false
            val yes = listOf("haan", "han", "yes", "kar do", "laga do", "हाँ", "हां", "लगा दो", "कर दो")
            if (yes.any { t.contains(it) } || t == "ha" || t == "हा") placeCall() else say("Theek hai, call nahi lagaya")
            return
        }
        val callWords = listOf("call", "कॉल", "फोन", "phone")
        if (callWords.none { t.contains(it) }) { say("Abhi main sirf call laga sakta hoon. Bolo: mummy ko call karo"); return }
        val name = extractName(t)
        if (name.isBlank()) { say("Kis ko call karna hai?"); return }
        val number = findNumber(name)
        if (number == null) { say("$name naam ka contact nahi mila"); return }
        pendingName = name; pendingNumber = number; waitingForYes = true
        say("$name ko call lagaun? Bolo dabakar haan ya na bolo")
    }

    private fun extractName(t: String): String {
        var s = t
        val junk = listOf("ko call karo", "ko call kar do", "ko call lagao", "को कॉल करो", "को कॉल कर दो", "को कॉल लगाओ",
            "को फोन करो", "ko phone karo", "call karo", "call", "कॉल", "करो", "please", "hey chat")
        for (j in junk) s = s.replace(j, " ")
        return s.trim()
    }

    private fun findNumber(name: String): String? {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        val c = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
            arrayOf("%$name%"), null
        )
        c.use { if (it != null && it.moveToFirst()) return it.getString(0) }
        return null
    }

    private fun placeCall() {
        val n = pendingNumber ?: return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            say("Call ki ijaazat dijiye"); return
        }
        say("${pendingName} ko call laga raha hoon")
        startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(n))))
    }

    override fun onDestroy() { recognizer?.destroy(); tts.shutdown(); super.onDestroy() }
}
