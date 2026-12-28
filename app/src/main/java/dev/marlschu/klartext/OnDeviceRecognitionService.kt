package dev.marlschu.klartext

import android.content.Intent
import android.os.Bundle
import android.os.RemoteException
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class OnDeviceRecognitionService : RecognitionService() {

    private var recognizer: OnDeviceSpeechRecognizer? = null
    private var session = 0L

    override fun onStartListening(recognizerIntent: Intent, listener: RecognitionService.Callback) {
        closeCurrent()
        val currentSession = ++session
        val currentRecognizer = OnDeviceSpeechRecognizer(this)
        recognizer = currentRecognizer
        val locale = recognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)
            ?.takeIf { it.isNotBlank() }
            ?.let { Locale.forLanguageTag(it) }
            ?: Locale.getDefault()

        currentRecognizer.start(
            locale = locale,
            onPartial = { text ->
                if (currentSession == session && text.isNotBlank()) {
                    deliver { listener.partialResults(text.resultBundle()) }
                }
            },
            onResult = { text ->
                if (currentSession == session) {
                    deliver { listener.results(text.resultBundle()) }
                    closeCurrent()
                }
            },
            onError = {
                if (currentSession == session) {
                    deliver { listener.error(SpeechRecognizer.ERROR_CLIENT) }
                    closeCurrent()
                }
            },
            onEndpoint = {
                if (currentSession == session) {
                    deliver { listener.endOfSpeech() }
                }
            },
        )
        if (currentSession == session) {
            deliver { listener.readyForSpeech(Bundle()) }
        }
    }

    override fun onCancel(listener: RecognitionService.Callback) {
        closeCurrent()
    }

    override fun onStopListening(listener: RecognitionService.Callback) {
        recognizer?.stopListening()
    }

    override fun onDestroy() {
        closeCurrent()
        super.onDestroy()
    }

    private fun closeCurrent() {
        session += 1
        recognizer?.close()
        recognizer = null
    }

    private fun deliver(block: () -> Unit) {
        try {
            block()
        } catch (_: RemoteException) {
            closeCurrent()
        }
    }

    private fun String.resultBundle(): Bundle = Bundle().apply {
        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(this@resultBundle))
    }
}
