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
    val sttModels: List<VoiceModelOption> = VoiceModelCatalog.sttModels,
    val ttsModels: List<VoiceModelOption> = VoiceModelCatalog.ttsModels,
    val hasModel: Boolean = false,
    val installedModelId: String? = null,
    val installedSttModelIds: Set<String> = emptySet(),
    val installedTtsModelIds: Set<String> = emptySet(),
    val selectedSttModelId: String = Prefs.selectedSttModelId,
    val selectedTtsModelId: String = Prefs.selectedTtsModelId,
    val downloadingModelId: String? = null,
    val downloadingVoiceModelId: String? = null,
    val downloadProgress: Int = 0,
    val voiceDownloadProgress: Int = 0,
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
    private var voiceDownloadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        val hasModel = ModelManager.hasModel(app)
        val installedStt = VoiceModelCatalog.sttModels
            .filter { VoiceModelManager.isInstalled(app, it) }
            .mapTo(mutableSetOf()) { it.id }
        val installedTts = VoiceModelCatalog.ttsModels
            .filter { VoiceModelManager.isInstalled(app, it) }
            .mapTo(mutableSetOf()) { it.id }
        _uiState.update {
            it.copy(
                hasModel = hasModel,
                installedModelId = if (hasModel) {
                    Prefs.selectedModelId.takeIf { id -> id.isNotBlank() }
                } else {
                    null
                },
                installedSttModelIds = installedStt,
                installedTtsModelIds = installedTts,
                selectedSttModelId = Prefs.selectedSttModelId,
                selectedTtsModelId = Prefs.selectedTtsModelId,
            )
        }
    }

    fun selectModel(option: ModelOption) {
        val state = _uiState.value
        if (state.downloadingModelId != null || state.downloadingVoiceModelId != null || state.importing) {
            return
        }
        if (state.hasModel && state.installedModelId == option.id) {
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
                    _uiState.update { current -> current.copy(downloadProgress = progress) }
                }
                Prefs.selectedModelId = option.id
                Prefs.backend = option.backend
                Prefs.modelUrl = option.url
                refresh()
                _uiState.update {
                    it.copy(message = "${option.name} is ready for offline use.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(message = "Download failed: ${t.message ?: "unknown error"}")
                }
                refresh()
            } finally {
                _uiState.update { it.copy(downloadingModelId = null) }
            }
        }
    }

    fun selectVoiceModel(option: VoiceModelOption) {
        val state = _uiState.value
        if (state.downloadingModelId != null || state.downloadingVoiceModelId != null || state.importing) {
            return
        }
        val installed = when (option.engine) {
            VoiceModelEngine.STT -> state.installedSttModelIds.contains(option.id)
            VoiceModelEngine.TTS -> state.installedTtsModelIds.contains(option.id)
        }
        if (installed) {
            VoiceModelManager.select(option)
            _uiState.update {
                when (option.engine) {
                    VoiceModelEngine.STT -> it.copy(
                        selectedSttModelId = option.id,
                        message = "${option.name} selected for speech recognition",
                    )
                    VoiceModelEngine.TTS -> it.copy(
                        selectedTtsModelId = option.id,
                        message = "${option.name} selected for spoken replies",
                    )
                }
            }
            return
        }

        voiceDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadingVoiceModelId = option.id,
                    voiceDownloadProgress = 0,
                    message = "Downloading ${option.name}. Keep klartext. open until it finishes.",
                )
            }
            try {
                VoiceModelManager.download(app, option) { progress ->
                    _uiState.update { current -> current.copy(voiceDownloadProgress = progress) }
                }
                VoiceModelManager.select(option)
                refresh()
                _uiState.update {
                    it.copy(message = "${option.name} is ready for offline use.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(message = "Voice model download failed: ${t.message ?: "unknown error"}")
                }
                refresh()
            } finally {
                _uiState.update { it.copy(downloadingVoiceModelId = null) }
            }
        }
    }

    fun deleteVoiceModel(option: VoiceModelOption) {
        VoiceModelManager.delete(app, option)
        refresh()
    }

    fun importModel(uri: Uri) {
        val state = _uiState.value
        if (state.downloadingModelId != null || state.downloadingVoiceModelId != null || state.importing) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(importing = true, message = "Importing model…", testResult = null) }
            try {
                LlmEngine.close()
                ModelManager.import(app, uri)
                refresh()
                _uiState.update { it.copy(message = "Model imported. klartext. is ready offline.") }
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
        val state = _uiState.value
        if (!state.hasModel || state.testing || state.downloadingModelId != null ||
            state.downloadingVoiceModelId != null
        ) {
            return
        }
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
        voiceDownloadJob?.cancel()
        super.onCleared()
    }
}
