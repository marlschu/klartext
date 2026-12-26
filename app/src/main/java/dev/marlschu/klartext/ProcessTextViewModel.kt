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
    val targetLanguage: String = Prefs.targetLanguage,
    val result: String = "",
    val status: ProcessStatus = ProcessStatus.IDLE,
    val error: String? = null,
) {
    val busy: Boolean
        get() = status == ProcessStatus.LOADING || status == ProcessStatus.THINKING
}

class ProcessTextViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val _uiState = MutableStateFlow(ProcessUiState())
    val uiState = _uiState.asStateFlow()
    private var job: Job? = null

    fun initialize(selectedText: String, readOnly: Boolean) {
        if (_uiState.value.initialized) return
        _uiState.update {
            it.copy(
                initialized = true,
                selectedText = selectedText,
                readOnly = readOnly,
                hasModel = ModelManager.hasModel(app),
                targetLanguage = Prefs.targetLanguage,
            )
        }
    }

    fun setTargetLanguage(language: String) {
        Prefs.targetLanguage = language
        _uiState.update { it.copy(targetLanguage = language) }
    }

    fun run(action: Prompts.Action) {
        val state = _uiState.value
        if (state.busy || state.selectedText.isBlank() || !state.hasModel) return
        job?.cancel()
        val prompt = Prompts.prompt(action, state.selectedText, state.targetLanguage)
        job = viewModelScope.launch {
            _uiState.update {
                it.copy(result = "", status = ProcessStatus.LOADING, error = null)
            }
            try {
                LlmEngine.ensureLoaded(app)
                _uiState.update { it.copy(status = ProcessStatus.THINKING) }
                LlmEngine.generate(prompt).collect { token ->
                    _uiState.update { current -> current.copy(result = current.result + token) }
                }
                _uiState.update { it.copy(status = ProcessStatus.DONE) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        status = ProcessStatus.ERROR,
                        error = t.message ?: "unknown error",
                    )
                }
            }
        }
    }

    override fun onCleared() {
        job?.cancel()
        super.onCleared()
    }
}
