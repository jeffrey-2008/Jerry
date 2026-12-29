package com.jerry.assistant

import ai.picovoice.porcupine.Porcupine
import ai.picovoice.porcupine.PorcupineManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import java.util.Locale

class JerryService : Service(), TextToSpeech.OnInitListener {

    private var porcupineManager: PorcupineManager? = null
    private lateinit var tts: TextToSpeech

    // Paste your free AccessKey from https://console.picovoice.ai/
    private val picovoiceKey = "YOUR_PICOVOICE_ACCESS_KEY"

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        startForegroundNotification()
        startWakeWord()
    }

    private fun startForegroundNotification() {
        val channelId = "jerry_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Jerry Voice Service", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Jerry is listening")
            .setContentText("Say the wake word anytime")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        startForeground(1, notification)
    }

    private fun startWakeWord() {
        if (picovoiceKey == "YOUR_PICOVOICE_ACCESS_KEY") return
        try {
            porcupineManager = PorcupineManager.Builder()
                .setAccessKey(picovoiceKey)
                .setKeywords(arrayOf(Porcupine.BuiltInKeyword.JARVIS))
                .setSensitivity(0.6f)
                .build(applicationContext) { _ ->
                    speak("Yes boss, listening.")
                    // Next upgrade: trigger Vosk SpeechService here and pass text to CommandRouter.execute(this, text)
                }
            porcupineManager?.start()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun speak(text: String) {
        if (::tts.isInitialized) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jerry_reply")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
        }
    }

    override fun onDestroy() {
        porcupineManager?.stop()
        porcupineManager?.delete()
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
