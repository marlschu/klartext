package dev.marlschu.klartext

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class OfflineTts(context: Context, private val onReady: (Boolean) -> Unit) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var utteranceId = 0L

    init {
        engine = TextToSpeech(appContext) { status ->
            mainHandler.post { initializeEngine(status) }
        }
    }

    fun speak(text: String, onDone: () -> Unit) {
        val current = engine
        if (!ready || current == null || text.isBlank()) {
            onDone()
            return
        }
        val id = "klartext-${++utteranceId}"
        current.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                if (utteranceId == id) onDone()
            }

            override fun onError(utteranceId: String?) {
                if (utteranceId == id) onDone()
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId == id) onDone()
            }
        })
        val result = current.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        if (result == TextToSpeech.ERROR) onDone()
    }

    fun stop() {
        engine?.stop()
    }

    fun close() {
        ready = false
        engine?.stop()
        engine?.shutdown()
        engine = null
    }

    private fun initializeEngine(status: Int) {
        val current = engine ?: return
        if (status != TextToSpeech.SUCCESS) {
            ready = false
            onReady(false)
            return
        }
        val locale = Locale.getDefault()
        val voice = runCatching {
            current.voices.orEmpty()
                .filter { !it.isNetworkConnectionRequired }
                .sortedWith(
                    compareByDescending<android.speech.tts.Voice> { it.locale.language == locale.language }
                        .thenByDescending { it.quality },
                )
                .firstOrNull()
        }.getOrNull()
        if (voice == null) {
            ready = false
            onReady(false)
            return
        }
        current.voice = voice
        current.setSpeechRate(1.05f)
        ready = true
        onReady(true)
    }
}
