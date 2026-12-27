package dev.marlschu.klartext

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val models: List<ModelOption> = ModelCatalog.models,
    val hasModel: Boolean = false,
    val installedModelId: String? = null,
    val downloadingModelId: String? = null,
    val downloadProgress: Int = 0,
    val importing: Boolean = false,
    val testing: Boolean = false,
    val testResult: String? = null,
    val message: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState = _uiState.asStateFlow()
    private var downloadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        val hasModel = ModelManager.hasModel(app)
        _uiState.update {
            it.copy(
                hasModel = hasModel,
                installedModelId = if (hasModel) Prefs.selectedModelId.takeIf { it.isNotBlank() } else null,
            )
        }
    }

    fun selectModel(option: ModelOption) {
        if (_uiState.value.downloadingModelId != null || _uiState.value.importing) return
        if (_uiState.value.hasModel && _uiState.value.installedModelId == option.id) {
            Prefs.backend = option.backend
            LlmEngine.close()
            _uiState.update { it.copy(message = "${option.name} selected") }
            return
        }
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadingModelId = option.id,
                    downloadProgress = 0,
                    testResult = null,
                    message = "Downloading ${option.name}. Keep klartext. open until it finishes.",
                )
            }
            try {
                LlmEngine.close()
                ModelManager.download(app, option) { progress ->
                    _uiState.update { state ->
                        state.copy(downloadProgress = progress)
                    }
                }
                Prefs.selectedModelId = option.id
                Prefs.backend = option.backend
                Prefs.modelUrl = option.url
                refresh()
                _uiState.update { it.copy(message = "${option.name} is ready. klartext. now works offline.") }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update { it.copy(message = "Download failed: ${t.message ?: "unknown error"}") }
                refresh()
            } finally {
                _uiState.update { it.copy(downloadingModelId = null) }
            }
        }
    }

    fun importModel(uri: Uri) {
        if (_uiState.value.downloadingModelId != null || _uiState.value.importing) return
        viewModelScope.launch {
            _uiState.update { it.copy(importing = true, message = "Importing model…", testResult = null) }
            try {
                LlmEngine.close()
                ModelManager.import(app, uri)
                refresh()
                _uiState.update { it.copy(message = "Model imported. klartext. now works offline.") }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update { it.copy(message = "Import failed: ${t.message ?: "unknown error"}") }
            } finally {
                _uiState.update { it.copy(importing = false) }
            }
        }
    }

    fun testModel() {
        if (!_uiState.value.hasModel || _uiState.value.testing) return
        viewModelScope.launch {
            _uiState.update { it.copy(testing = true, testResult = null, message = "Loading model…") }
            try {
                LlmEngine.ensureLoaded(app)
                _uiState.update { it.copy(message = "Generating a local test response…") }
                val result = StringBuilder()
                LlmEngine.generate("Say hello in one short sentence.").collect { result.append(it) }
                _uiState.update {
                    it.copy(testResult = result.toString(), message = "Local model test complete")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update { it.copy(message = "Model test failed: ${t.message ?: "unknown error"}") }
            } finally {
                _uiState.update { it.copy(testing = false) }
            }
        }
    }

    override fun onCleared() {
        downloadJob?.cancel()
        super.onCleared()
    }
}
