package com.jerry.assistant

import ai.picovoice.porcupine.Porcupine
import ai.picovoice.porcupine.PorcupineManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import java.util.Locale

class JerryService : Service(), TextToSpeech.OnInitListener {

    private var porcupineManager: PorcupineManager? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private lateinit var tts: TextToSpeech
    private val mainHandler = Handler(Looper.getMainLooper())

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
            .setContentTitle("Jerry is online")
            .setContentText("Say \"Jarvis\" anytime")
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
                .setSensitivity(0.65f)
                .build(applicationContext) { _ ->
                    // Pause wake word while listening to the command
                    porcupineManager?.stop()
                    speak("Yes boss?", "wake_reply")
                }
            porcupineManager?.start()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun startCommandListening() {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                speak("Speech recognition is unavailable.", "done")
                return@post
            }

            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spokenText = matches?.firstOrNull().orEmpty()
                        if (spokenText.isNotBlank()) {
                            val reply = CommandRouter.execute(this@JerryService, spokenText)
                            val finalReply = if (reply.isNotEmpty()) reply else "I heard: $spokenText"
                            speak(finalReply, "done")
                        } else {
                            resumeWakeWord()
                        }
                    }

                    override fun onError(error: Int) {
                        resumeWakeWord()
                    }

                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            }
            speechRecognizer?.startListening(intent)
        }
    }

    private fun resumeWakeWord() {
        mainHandler.post {
            try {
                porcupineManager?.start()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun speak(text: String, utteranceId: String) {
        if (::tts.isInitialized) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    when (utteranceId) {
                        "wake_reply" -> startCommandListening()
                        "done" -> resumeWakeWord()
                    }
                }
                override fun onError(utteranceId: String?) {
                    resumeWakeWord()
                }
            })
        }
    }

    override fun onDestroy() {
        porcupineManager?.stop()
        porcupineManager?.delete()
        speechRecognizer?.destroy()
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
