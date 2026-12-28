package dev.marlschu.klartext

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTts as SherpaOfflineTts
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class OfflineTts(context: Context, private val onReady: (Boolean) -> Unit) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var kokoroEngine: SherpaOfflineTts? = null
    private var loadedModelId: String? = null
    private var playbackJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var generation = 0L
    private var closed = false

    @Volatile
    private var systemReady = false

    private val systemTts = SystemOfflineTts(appContext) { ready ->
        systemReady = ready
        notifyReady()
    }

    init {
        notifyReady()
    }

    fun isReady(locale: Locale = Locale.getDefault()): Boolean {
        val kokoroUsable = VoiceModelManager.selectedTts(appContext)
            ?.let { VoiceModelCatalog.supportsKokoro(locale) } == true
        return kokoroUsable || systemReady
    }

    fun speak(
        text: String,
        onDone: () -> Unit,
        onError: (String) -> Unit = {},
        locale: Locale = Locale.getDefault(),
    ) {
        if (text.isBlank()) {
            onDone()
            return
        }
        val currentGeneration = synchronized(lock) {
            if (closed) throw IllegalStateException("Text-to-speech is closed")
            generation += 1
            generation
        }
        playbackJob?.cancel()
        stopAudio()
        val option = VoiceModelManager.selectedTts(appContext)
        if (option != null && VoiceModelCatalog.supportsKokoro(locale)) {
            playbackJob = scope.launch {
                speakKokoro(option, text, locale, currentGeneration, onDone, onError)
            }
        } else if (systemReady) {
            systemTts.speak(
                text = text,
                locale = locale,
                onComplete = { complete(currentGeneration, onDone) },
                onFailure = { message -> fail(currentGeneration, onError, message) },
            )
        } else {
            fail(currentGeneration, onError, appContext.getString(R.string.voice_no_tts))
        }
    }

    fun stop() {
        val currentJob = synchronized(lock) {
            generation += 1
            playbackJob
        }
        currentJob?.cancel()
        stopAudio()
        systemTts.stop()
    }

    fun close() {
        val currentJob = synchronized(lock) {
            closed = true
            generation += 1
            playbackJob
        }
        currentJob?.cancel()
        stopAudio()
        systemTts.close()
        scope.cancel()
        if (currentJob == null) {
            releaseEngine()
        } else {
            currentJob.invokeOnCompletion { releaseEngine() }
        }
    }

    private suspend fun speakKokoro(
        option: VoiceModelOption,
        text: String,
        locale: Locale,
        currentGeneration: Long,
        onDone: () -> Unit,
        onError: (String) -> Unit,
    ) {
        try {
            val engine = ensureEngine(option)
            val audio = engine.generateWithConfig(
                text = text,
                config = GenerationConfig(
                    sid = option.speakerId,
                    speed = Prefs.voiceSpeed,
                    extra = mapOf("lang" to if (locale.language == "zh") "zh" else "en-us"),
                ),
            )
            if (!isCurrent(currentGeneration)) return
            if (audio.samples.isEmpty()) throw IOException("Kokoro generated no audio")
            play(audio.samples, audio.sampleRate, currentGeneration)
            complete(currentGeneration, onDone)
        } catch (error: Throwable) {
            fail(
                currentGeneration,
                onError,
                error.message ?: appContext.getString(R.string.voice_no_tts),
            )
        }
    }

    private fun ensureEngine(option: VoiceModelOption): SherpaOfflineTts = synchronized(lock) {
        if (closed) throw IllegalStateException("Text-to-speech is closed")
        val existing = kokoroEngine
        if (existing != null && loadedModelId == option.id) return@synchronized existing
        existing?.release()
        val lexicon = listOf("lexicon-us-en.txt", "lexicon-gb-en.txt", "lexicon-zh.txt")
            .joinToString(",") { path ->
                VoiceModelManager.modelFile(appContext, option, path).absolutePath
            }
        val ruleFsts = listOf("phone-zh.fst", "date-zh.fst", "number-zh.fst")
            .joinToString(",") { path ->
                VoiceModelManager.modelFile(appContext, option, path).absolutePath
            }
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(
                    model = VoiceModelManager.modelFile(
                        appContext,
                        option,
                        option.modelFile,
                    ).absolutePath,
                    voices = VoiceModelManager.modelFile(
                        appContext,
                        option,
                        "voices.bin",
                    ).absolutePath,
                    tokens = VoiceModelManager.modelFile(
                        appContext,
                        option,
                        option.tokensFile,
                    ).absolutePath,
                    lexicon = lexicon,
                ),
                numThreads = if (option.tier == VoiceModelTier.HIGH) 4 else 2,
                debug = false,
                provider = "cpu",
            ),
            ruleFsts = ruleFsts,
            maxNumSentences = 2,
        )
        val created = SherpaOfflineTts(assetManager = null, config = config)
        kokoroEngine = created
        loadedModelId = option.id
        created
    }

    private fun play(samples: FloatArray, sampleRate: Int, currentGeneration: Long) {
        val minimumBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT,
        )
        if (minimumBuffer <= 0) throw IOException("No audio playback buffer is available")
        val attributes = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setSampleRate(sampleRate)
            .build()
        val track = AudioTrack(
            attributes,
            format,
            maxOf(minimumBuffer, 2048),
            AudioTrack.MODE_STREAM,
            AudioManager.AUDIO_SESSION_ID_GENERATE,
        )
        synchronized(lock) { audioTrack = track }
        try {
            track.play()
            var offset = 0
            while (offset < samples.size && isCurrent(currentGeneration)) {
                val count = minOf(2048, samples.size - offset)
                val written = track.write(samples, offset, count, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) throw IOException("Audio playback failed with error $written")
                offset += written
            }
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
            synchronized(lock) {
                if (audioTrack === track) audioTrack = null
            }
        }
    }

    private fun stopAudio() {
        val track = synchronized(lock) {
            audioTrack.also { audioTrack = null }
        }
        runCatching { track?.stop() }
        runCatching { track?.release() }
    }

    private fun releaseEngine() {
        synchronized(lock) {
            kokoroEngine?.release()
            kokoroEngine = null
            loadedModelId = null
        }
    }

    private fun isCurrent(currentGeneration: Long): Boolean = synchronized(lock) {
        !closed && generation == currentGeneration
    }

    private fun complete(currentGeneration: Long, onDone: () -> Unit) {
        mainHandler.post {
            if (isCurrent(currentGeneration)) onDone()
        }
    }

    private fun fail(currentGeneration: Long, onError: (String) -> Unit, message: String) {
        mainHandler.post {
            if (isCurrent(currentGeneration)) onError(message)
        }
    }

    private fun notifyReady() {
        mainHandler.post { onReady(isReady()) }
    }
}

private class SystemOfflineTts(
    context: Context,
    private val onReady: (Boolean) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var utteranceId = 0L

    @Volatile
    var ready: Boolean = false
        private set

    init {
        engine = TextToSpeech(appContext) { status ->
            mainHandler.post { initializeEngine(status) }
        }
    }

    fun speak(
        text: String,
        locale: Locale,
        onComplete: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        val current = engine
        if (!ready || current == null || !selectVoice(current, locale)) {
            onFailure(appContext.getString(R.string.voice_no_tts))
            return
        }
        val id = "klartext-${++utteranceId}"
        current.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                if (utteranceId == id) onComplete()
            }

            override fun onError(utteranceId: String?) {
                if (utteranceId == id) onFailure(appContext.getString(R.string.voice_no_tts))
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId == id) onComplete()
            }
        })
        val result = current.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        if (result == TextToSpeech.ERROR) onFailure(appContext.getString(R.string.voice_no_tts))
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
        ready = selectVoice(current, Locale.getDefault())
        onReady(ready)
    }

    private fun selectVoice(current: TextToSpeech, locale: Locale): Boolean {
        val voice = runCatching {
            current.voices.orEmpty()
                .filter { !it.isNetworkConnectionRequired }
                .sortedWith(
                    compareByDescending<android.speech.tts.Voice> { it.locale.language == locale.language }
                        .thenByDescending { it.quality },
                )
                .firstOrNull()
        }.getOrNull() ?: return false
        current.voice = voice
        current.setSpeechRate(Prefs.voiceSpeed)
        return true
    }
}
