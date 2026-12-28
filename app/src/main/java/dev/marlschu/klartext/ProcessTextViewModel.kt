package dev.marlschu.klartext

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ProcessStatus {
    IDLE,
    LOADING,
    THINKING,
    DONE,
    ERROR,
}

data class ProcessUiState(
    val initialized: Boolean = false,
    val selectedText: String = "",
    val readOnly: Boolean = false,
    val hasModel: Boolean = false,
    val modelName: String = "",
    val backend: String = Prefs.backend,
    val targetLanguage: String = Prefs.targetLanguage,
    val thinkingEnabled: Boolean = Prefs.thinkingEnabled,
    val result: String = "",
    val status: ProcessStatus = ProcessStatus.IDLE,
    val error: String? = null,
    val lastAction: Prompts.Action? = null,
    val speaking: Boolean = false,
    val speechError: String? = null,
) {
    val busy: Boolean
        get() = status == ProcessStatus.LOADING || status == ProcessStatus.THINKING
}

class ProcessTextViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val _uiState = MutableStateFlow(ProcessUiState())
    val uiState = _uiState.asStateFlow()
    private val tts = OfflineTts(app) {}
    private var job: Job? = null
    private var activeGeneration: Generation? = null

    fun initialize(selectedText: String, readOnly: Boolean) {
        if (_uiState.value.initialized) return
        val selectedId = Prefs.selectedModelId
        val modelName = ModelCatalog.byId(selectedId)?.name ?: app.getString(
            if (selectedId == ModelManager.IMPORTED_MODEL_ID) {
                R.string.imported_model
            } else {
                R.string.unknown_model
            },
        )
        _uiState.update {
            it.copy(
                initialized = true,
                selectedText = selectedText,
                readOnly = readOnly,
                hasModel = ModelManager.hasModel(app),
                modelName = modelName,
                backend = Prefs.backend,
                targetLanguage = Prefs.targetLanguage,
                thinkingEnabled = Prefs.thinkingEnabled,
            )
        }
    }

    fun setTargetLanguage(language: String) {
        Prefs.targetLanguage = language
        _uiState.update { it.copy(targetLanguage = language) }
    }

    fun toggleThinking() {
        if (_uiState.value.busy) return
        val enabled = !Prefs.thinkingEnabled
        Prefs.thinkingEnabled = enabled
        _uiState.update { it.copy(thinkingEnabled = enabled) }
    }

    fun run(action: Prompts.Action) {
        val state = _uiState.value
        if (state.busy || state.selectedText.isBlank() || !state.hasModel) return
        job?.cancel()
        activeGeneration?.cancel()
        activeGeneration = null
        tts.stop()
        val prompt = Prompts.prompt(action, state.selectedText, state.targetLanguage)
        job = viewModelScope.launch {
            var generation: Generation? = null
            _uiState.update {
                it.copy(
                    result = "",
                    status = ProcessStatus.LOADING,
                    error = null,
                    lastAction = action,
                    speaking = false,
                    speechError = null,
                    thinkingEnabled = Prefs.thinkingEnabled,
                )
            }
            try {
                LlmEngine.ensureLoaded(app)
                val currentGeneration = LlmEngine.startGeneration(prompt)
                generation = currentGeneration
                activeGeneration = currentGeneration
                _uiState.update { it.copy(status = ProcessStatus.THINKING) }
                currentGeneration.text().collect { token ->
                    _uiState.update { current -> current.copy(result = current.result + token) }
                }
                activeGeneration = null
                _uiState.update { it.copy(status = ProcessStatus.DONE) }
                if (action == Prompts.Action.EXPLAIN && Prefs.speakExplanations) {
                    speakResult()
                }
            } catch (e: CancellationException) {
                _uiState.update { current ->
                    if (current.busy) {
                        current.copy(
                            status = if (current.result.isBlank()) {
                                ProcessStatus.IDLE
                            } else {
                                ProcessStatus.DONE
                            },
                        )
                    } else {
                        current
                    }
                }
                throw e
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        status = ProcessStatus.ERROR,
                        error = t.message ?: "unknown error",
                    )
                }
            } finally {
                if (activeGeneration === generation) activeGeneration = null
            }
        }
    }

    fun stopGeneration() {
        if (!_uiState.value.busy) return
        val generation = activeGeneration
        activeGeneration = null
        generation?.cancel()
        job?.cancel()
        job = null
        _uiState.update { current ->
            current.copy(
                status = if (current.result.isBlank()) {
                    ProcessStatus.IDLE
                } else {
                    ProcessStatus.DONE
                },
                error = null,
            )
        }
    }

    fun speakResult() {
        val text = _uiState.value.result
        if (text.isBlank() || _uiState.value.speaking) return
        tts.stop()
        _uiState.update { it.copy(speaking = true, speechError = null) }
        try {
            tts.speak(
                text = text,
                onDone = { _uiState.update { it.copy(speaking = false) } },
                onError = { message ->
                    _uiState.update { it.copy(speaking = false, speechError = message) }
                },
                locale = VoiceModelCatalog.localeForLanguage(Prefs.targetLanguage),
            )
        } catch (t: Throwable) {
            _uiState.update {
                it.copy(speaking = false, speechError = t.message ?: "unknown error")
            }
        }
    }

    fun stopSpeaking() {
        tts.stop()
        _uiState.update { it.copy(speaking = false) }
    }

    override fun onCleared() {
        activeGeneration?.cancel()
        job?.cancel()
        tts.close()
        super.onCleared()
    }
}
