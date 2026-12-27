package dev.marlschu.klartext

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class VoiceStatus {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR,
}

data class VoiceMessage(
    val id: Long,
    val text: String,
    val isUser: Boolean,
)

data class VoiceUiState(
    val messages: List<VoiceMessage> = emptyList(),
    val partialText: String = "",
    val status: VoiceStatus = VoiceStatus.IDLE,
    val error: String? = null,
    val apiSupported: Boolean = false,
    val recognitionAvailable: Boolean = false,
    val offlineTtsAvailable: Boolean = false,
    val microphoneGranted: Boolean = false,
    val hasModel: Boolean = false,
    val voiceReplies: Boolean = true,
    val thinkingEnabled: Boolean = Prefs.thinkingEnabled,
)

class VoiceAssistantController(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val recognizer = OnDeviceSpeechRecognizer(appContext)
    private val tts = OfflineTts(appContext) { ready ->
        _state.update { it.copy(offlineTtsAvailable = ready) }
    }
    private val _state = MutableStateFlow(
        VoiceUiState(
            apiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            recognitionAvailable = recognizer.isAvailable(),
            microphoneGranted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
            hasModel = ModelManager.hasModel(appContext),
            voiceReplies = Prefs.voiceReplies,
            thinkingEnabled = Prefs.thinkingEnabled,
        ),
    )
    val state = _state.asStateFlow()
    private var generationJob: Job? = null
    private var activeGeneration: Generation? = null
    private var nextMessageId = 0L
    private var interactionVersion = 0L

    fun toggleMicrophone() {
        when (_state.value.status) {
            VoiceStatus.LISTENING -> {
                recognizer.stopListening()
                _state.update { it.copy(status = VoiceStatus.THINKING) }
                return
            }
            VoiceStatus.THINKING,
            VoiceStatus.SPEAKING,
            -> {
                interactionVersion++
                cancelGeneration()
                recognizer.close()
                tts.stop()
                _state.update { it.copy(status = VoiceStatus.IDLE, partialText = "") }
                return
            }
            else -> Unit
        }
        interactionVersion++
        cancelGeneration()
        tts.stop()
        recognizer.close()
        startListening()
    }

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val hasModel = ModelManager.hasModel(appContext)
        _state.update { it.copy(hasModel = hasModel) }
        if (!hasModel) {
            _state.update {
                it.copy(
                    status = VoiceStatus.ERROR,
                    error = appContext.getString(R.string.voice_no_model),
                )
            }
            return
        }
        interactionVersion++
        cancelGeneration()
        recognizer.close()
        tts.stop()
        handleUserText(trimmed, interactionVersion)
    }

    fun toggleVoiceReplies() {
        val enabled = !_state.value.voiceReplies
        Prefs.voiceReplies = enabled
        if (!enabled) tts.stop()
        _state.update {
            it.copy(
                voiceReplies = enabled,
                status = if (!enabled && it.status == VoiceStatus.SPEAKING) {
                    VoiceStatus.IDLE
                } else {
                    it.status
                },
            )
        }
    }

    fun toggleThinking() {
        if (_state.value.status == VoiceStatus.THINKING) return
        val enabled = !Prefs.thinkingEnabled
        Prefs.thinkingEnabled = enabled
        _state.update { it.copy(thinkingEnabled = enabled) }
    }

    fun stop() {
        interactionVersion++
        cancelGeneration()
        recognizer.close()
        tts.stop()
        _state.update { it.copy(status = VoiceStatus.IDLE, partialText = "") }
    }

    fun close() {
        interactionVersion++
        cancelGeneration()
        recognizer.close()
        tts.close()
        scope.cancel()
    }

    private fun cancelGeneration() {
        val generation = activeGeneration
        activeGeneration = null
        generation?.cancel()
        generationJob?.cancel()
        generationJob = null
    }

    private fun startListening() {
        _state.update {
            it.copy(
                recognitionAvailable = recognizer.isAvailable(),
                offlineTtsAvailable = tts.isReady(),
                microphoneGranted = ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED,
                hasModel = ModelManager.hasModel(appContext),
            )
        }
        val interaction = interactionVersion
        val state = _state.value
        val error = when {
            !state.hasModel -> appContext.getString(R.string.voice_no_model)
            !state.apiSupported -> appContext.getString(R.string.voice_api)
            !state.microphoneGranted -> appContext.getString(R.string.voice_no_mic)
            !state.recognitionAvailable -> appContext.getString(R.string.voice_no_recognition)
            _state.value.voiceReplies && !state.offlineTtsAvailable -> appContext.getString(R.string.voice_no_tts)
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(status = VoiceStatus.ERROR, error = error) }
            return
        }

        _state.update {
            it.copy(
                status = VoiceStatus.LISTENING,
                error = null,
                partialText = "",
            )
        }
        recognizer.start(
            locale = Locale.getDefault(),
            onPartial = { text ->
                if (interaction == interactionVersion && _state.value.status == VoiceStatus.LISTENING) {
                    _state.update { it.copy(partialText = text) }
                }
            },
            onResult = { text ->
                if (interaction == interactionVersion) handleUserText(text, interaction)
            },
            onError = { message ->
                if (interaction == interactionVersion) {
                    cancelGeneration()
                    _state.update {
                        it.copy(
                            status = VoiceStatus.ERROR,
                            error = message,
                            partialText = "",
                        )
                    }
                }
            },
            onEndpoint = {
                if (interaction == interactionVersion && _state.value.status == VoiceStatus.LISTENING) {
                    _state.update { it.copy(status = VoiceStatus.THINKING) }
                }
            },
        )
    }

    private fun handleUserText(text: String, interaction: Long) {
        if (interaction != interactionVersion) return
        val userMessage = VoiceMessage(++nextMessageId, text, isUser = true)
        _state.update {
            it.copy(
                messages = it.messages + userMessage,
                partialText = "",
                status = VoiceStatus.THINKING,
                error = null,
            )
        }
        generationJob = scope.launch {
            var generation: Generation? = null
            try {
                LlmEngine.ensureLoaded(appContext)
                if (interaction != interactionVersion) return@launch
                val prompt = VoicePrompt.build(_state.value.messages)
                val assistantId = ++nextMessageId
                _state.update {
                    it.copy(messages = it.messages + VoiceMessage(assistantId, "", isUser = false))
                }
                val currentGeneration = LlmEngine.startGeneration(prompt)
                generation = currentGeneration
                activeGeneration = currentGeneration
                currentGeneration.text().collect { token ->
                    appendToMessage(assistantId, token, interaction)
                }
                if (activeGeneration === currentGeneration) activeGeneration = null
                if (interaction != interactionVersion) return@launch
                val response = _state.value.messages
                    .firstOrNull { it.id == assistantId }
                    ?.text
                    .orEmpty()
                    .trim()
                if (response.isNotEmpty() && _state.value.voiceReplies) {
                    _state.update { it.copy(status = VoiceStatus.SPEAKING) }
                    tts.speak(
                        text = response,
                        onDone = {
                            if (interaction == interactionVersion) {
                                _state.update { current ->
                                    if (current.status == VoiceStatus.SPEAKING) {
                                        current.copy(status = VoiceStatus.IDLE)
                                    } else {
                                        current
                                    }
                                }
                            }
                        },
                        onError = { message ->
                            if (interaction == interactionVersion) {
                                _state.update {
                                    it.copy(status = VoiceStatus.ERROR, error = message)
                                }
                            }
                        },
                    )
                } else {
                    _state.update { it.copy(status = VoiceStatus.IDLE) }
                }
            } catch (e: CancellationException) {
                if (interaction == interactionVersion && _state.value.status == VoiceStatus.THINKING) {
                    _state.update { it.copy(status = VoiceStatus.IDLE) }
                }
                throw e
            } catch (t: Throwable) {
                if (interaction == interactionVersion) {
                    _state.update {
                        it.copy(
                            status = VoiceStatus.ERROR,
                            error = t.message ?: "unknown error",
                        )
                    }
                }
            } finally {
                if (activeGeneration === generation) activeGeneration = null
            }
        }
    }

    private fun appendToMessage(id: Long, token: String, interaction: Long) {
        if (interaction != interactionVersion) return
        _state.update { current ->
            current.copy(
                messages = current.messages.map { message ->
                    if (message.id == id) message.copy(text = message.text + token) else message
                },
            )
        }
    }
}
