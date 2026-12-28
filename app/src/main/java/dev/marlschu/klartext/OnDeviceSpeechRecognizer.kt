package dev.marlschu.klartext

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineStream
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale
import kotlin.concurrent.thread

class OnDeviceSpeechRecognizer(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var worker: Thread? = null
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var generation = 0L

    @Volatile
    private var recording = false

    @Volatile
    private var stopRequested = false

    fun isAvailable(): Boolean = VoiceModelManager.hasStt(appContext)

    fun start(
        locale: Locale,
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onEndpoint: () -> Unit,
    ) {
        close()
        if (!isAvailable()) {
            onError(appContext.getString(R.string.voice_no_recognition))
            return
        }
        if (ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            onError(appContext.getString(R.string.voice_no_mic))
            return
        }

        val currentGeneration = synchronized(lock) {
            generation += 1
            stopRequested = false
            recording = true
            generation
        }
        val currentWorker = thread(start = false, name = "klartext-stt", isDaemon = true) {
            runRecognition(
                currentGeneration,
                locale,
                onResult,
                onError,
                onEndpoint,
            )
        }
        synchronized(lock) { worker = currentWorker }
        currentWorker.start()
    }

    fun stopListening() {
        stopRequested = true
        recording = false
        stopAudio()
    }

    fun close() {
        val currentWorker = synchronized(lock) {
            generation += 1
            recording = false
            stopRequested = true
            worker.also { worker = null }
        }
        stopAudio()
        currentWorker?.interrupt()
    }

    @SuppressLint("MissingPermission")
    private fun runRecognition(
        currentGeneration: Long,
        locale: Locale,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onEndpoint: () -> Unit,
    ) {
        var recognizer: OfflineRecognizer? = null
        var stream: OfflineStream? = null
        var recorder: AudioRecord? = null
        var started = false
        try {
            val option = VoiceModelManager.selectedStt(appContext)
                ?: throw IllegalStateException(appContext.getString(R.string.voice_no_recognition))
            val currentRecognizer = createRecognizer(option, locale)
            recognizer = currentRecognizer
            if (!isCurrent(currentGeneration)) return

            val minimumBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minimumBuffer <= 0) throw IOException("No microphone buffer is available")
            val currentRecorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minimumBuffer, 2048) * 2,
            )
            recorder = currentRecorder
            if (currentRecorder.state != AudioRecord.STATE_INITIALIZED) {
                throw IOException("Could not initialize the microphone")
            }
            synchronized(lock) { audioRecord = currentRecorder }
            currentRecorder.startRecording()
            started = true

            val pcm = ByteArrayOutputStream()
            val buffer = ShortArray(1024)
            while (isCurrent(currentGeneration) && recording && !stopRequested) {
                val count = currentRecorder.read(buffer, 0, buffer.size)
                if (count > 0) {
                    for (index in 0 until count) {
                        val value = buffer[index].toInt()
                        pcm.write(value and 0xff)
                        pcm.write((value shr 8) and 0xff)
                    }
                    if (pcm.size() >= MAX_RECORDING_BYTES) {
                        stopRequested = true
                        recording = false
                    }
                } else if (count < 0 && recording && !stopRequested) {
                    throw IOException("Microphone read failed with error $count")
                }
            }

            if (started) postIfCurrent(currentGeneration) { onEndpoint() }
            val samples = pcm.samples()
            if (samples.isEmpty()) {
                postError(currentGeneration, appContext.getString(R.string.voice_no_match), onError)
                return
            }

            val currentStream = currentRecognizer.createStream()
            stream = currentStream
            currentStream.acceptWaveform(samples, SAMPLE_RATE)
            currentRecognizer.decode(currentStream)
            val text = currentRecognizer.getResult(currentStream).text.trim()
            if (text.isBlank()) {
                postError(currentGeneration, appContext.getString(R.string.voice_no_match), onError)
            } else {
                postIfCurrent(currentGeneration) { onResult(text) }
            }
        } catch (error: SecurityException) {
            postError(currentGeneration, appContext.getString(R.string.voice_no_mic), onError)
        } catch (error: Throwable) {
            if (isCurrent(currentGeneration)) {
                val message = error.message ?: appContext.getString(R.string.voice_no_match)
                postError(
                    currentGeneration,
                    appContext.getString(R.string.voice_local_error, message),
                    onError,
                )
            }
        } finally {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            runCatching { stream?.release() }
            runCatching { recognizer?.release() }
            synchronized(lock) {
                if (generation == currentGeneration) {
                    recording = false
                    audioRecord = null
                    worker = null
                }
            }
        }
    }

    private fun createRecognizer(option: VoiceModelOption, locale: Locale): OfflineRecognizer {
        val config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
            modelConfig = OfflineModelConfig(
                whisper = OfflineWhisperModelConfig(
                    encoder = VoiceModelManager.modelFile(
                        appContext,
                        option,
                        option.encoderFile,
                    ).absolutePath,
                    decoder = VoiceModelManager.modelFile(
                        appContext,
                        option,
                        option.decoderFile,
                    ).absolutePath,
                    language = locale.language.ifBlank { "en" },
                    task = "transcribe",
                ),
                tokens = VoiceModelManager.modelFile(
                    appContext,
                    option,
                    option.tokensFile,
                ).absolutePath,
                numThreads = if (option.tier == VoiceModelTier.HIGH) 4 else 2,
                debug = false,
                provider = "cpu",
                modelType = "whisper",
            ),
        )
        return OfflineRecognizer(assetManager = null, config = config)
    }

    private fun stopAudio() {
        val recorder = synchronized(lock) { audioRecord }
        runCatching { recorder?.stop() }
    }

    private fun isCurrent(currentGeneration: Long): Boolean = generation == currentGeneration

    private fun postIfCurrent(currentGeneration: Long, block: () -> Unit) {
        if (!isCurrent(currentGeneration)) return
        mainHandler.post {
            if (isCurrent(currentGeneration)) block()
        }
    }

    private fun postError(
        currentGeneration: Long,
        message: String,
        onError: (String) -> Unit,
    ) {
        postIfCurrent(currentGeneration) { onError(message) }
    }

    private fun ByteArrayOutputStream.samples(): FloatArray {
        val bytes = toByteArray()
        val result = FloatArray(bytes.size / 2)
        for (index in result.indices) {
            val value = (bytes[index * 2].toInt() and 0xff) or
                (bytes[index * 2 + 1].toInt() shl 8)
            result[index] = value.toShort() / 32768.0f
        }
        return result
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val MAX_RECORDING_BYTES = SAMPLE_RATE * 2 * 30
    }
}
