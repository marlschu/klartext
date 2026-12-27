package dev.marlschu.klartext

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import java.util.Locale

data class VoiceCapabilities(
    val apiSupported: Boolean = false,
    val recognitionAvailable: Boolean = false,
    val offlineTtsAvailable: Boolean = false,
    val microphoneGranted: Boolean = false,
    val assistantHeld: Boolean = false,
) {
    val isReady: Boolean
        get() = apiSupported && recognitionAvailable && offlineTtsAvailable && microphoneGranted
}

object VoiceCapabilityChecker {

    fun check(context: Context, onResult: (VoiceCapabilities) -> Unit) {
        val appContext = context.applicationContext
        val apiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val kokoroUsable = VoiceModelManager.selectedTts(appContext)
            ?.let { VoiceModelCatalog.supportsKokoro(Locale.getDefault()) } == true
        val base = VoiceCapabilities(
            apiSupported = apiSupported,
            recognitionAvailable = VoiceModelManager.hasStt(appContext),
            offlineTtsAvailable = kokoroUsable,
            microphoneGranted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
            assistantHeld = AssistantRole.isHeld(appContext),
        )

        lateinit var engine: TextToSpeech
        engine = TextToSpeech(appContext) { status ->
            val systemOffline = status == TextToSpeech.SUCCESS && runCatching {
                engine.voices.orEmpty().any { !it.isNetworkConnectionRequired }
            }.getOrDefault(false)
            engine.shutdown()
            onResult(base.copy(offlineTtsAvailable = kokoroUsable || systemOffline))
        }
    }
}
