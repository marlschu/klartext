package dev.marlschu.klartext

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.RemoteException
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class OnDeviceRecognitionService : RecognitionService() {

    private var recognizer: SpeechRecognizer? = null

    override fun onStartListening(recognizerIntent: Intent, listener: RecognitionService.Callback) {
        closeCurrent()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            !SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        ) {
            deliver { listener.error(SpeechRecognizer.ERROR_CLIENT) }
            return
        }

        val current = SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        recognizer = current
        current.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                deliver { listener.readyForSpeech(params) }
            }

            override fun onBeginningOfSpeech() {
                deliver { listener.beginningOfSpeech() }
            }

            override fun onRmsChanged(rmsdB: Float) {
                deliver { listener.rmsChanged(rmsdB) }
            }

            override fun onBufferReceived(buffer: ByteArray?) {
                deliver { listener.bufferReceived(buffer) }
            }

            override fun onEndOfSpeech() {
                deliver { listener.endOfSpeech() }
            }

            override fun onError(error: Int) {
                deliver { listener.error(error) }
                closeCurrent()
            }

            override fun onResults(results: Bundle?) {
                deliver { listener.results(results) }
                closeCurrent()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                deliver { listener.partialResults(partialResults) }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        current.startListening(recognizerIntent)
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
        val current = recognizer
        recognizer = null
        current?.cancel()
        current?.destroy()
    }

    private fun deliver(block: () -> Unit) {
        try {
            block()
        } catch (_: RemoteException) {
            closeCurrent()
        }
    }
}
