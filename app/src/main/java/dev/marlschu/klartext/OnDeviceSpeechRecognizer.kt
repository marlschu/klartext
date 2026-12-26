package dev.marlschu.klartext

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.core.content.ContextCompat
import java.util.Locale

class OnDeviceSpeechRecognizer(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
    fun isAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun start(
        locale: Locale,
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onEndpoint: () -> Unit,
    ) {
        close()
        if (!isAvailable()) {
            onError(context.getString(R.string.voice_no_recognition))
            return
        }
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            onError(context.getString(R.string.voice_no_mic))
            return
        }

        val current = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = current
        current.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                onEndpoint()
            }

            override fun onError(error: Int) {
                onError(errorMessage(error))
            }

            override fun onResults(results: Bundle?) {
                val text = results.text()
                if (text.isBlank()) onError(context.getString(R.string.voice_no_match))
                else onResult(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                onPartial(partialResults.text())
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        current.startListening(intent)
    }

    fun stopListening() {
        recognizer?.stopListening()
    }

    fun close() {
        val current = recognizer
        recognizer = null
        current?.cancel()
        current?.destroy()
    }

    private fun errorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> context.getString(R.string.voice_no_mic)
        SpeechRecognizer.ERROR_NO_MATCH -> context.getString(R.string.voice_no_match)
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER,
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
        -> context.getString(R.string.voice_network_error, error)
        else -> context.getString(R.string.voice_recognition_error, error)
    }

    private fun Bundle?.text(): String =
        this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
}
