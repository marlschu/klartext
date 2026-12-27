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
    val installedModelIds: Set<String> = emptySet(),
    val selectedModelId: String = Prefs.selectedModelId,
    val installedSttModelIds: Set<String> = emptySet(),
    val installedTtsModelIds: Set<String> = emptySet(),
    val selectedSttModelId: String = Prefs.selectedSttModelId,
    val selectedTtsModelId: String = Prefs.selectedTtsModelId,
    val downloadProgress: Map<String, Int> = emptyMap(),
    val importing: Boolean = false,
    val testing: Boolean = false,
    val testResult: String? = null,
    val message: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState = _uiState.asStateFlow()
    private var lastDownloadRevision = -1L
    private var testJob: Job? = null
    private var testGeneration: Generation? = null

    init {
        refresh()
        viewModelScope.launch {
            DownloadCenter.state.collect { download ->
                _uiState.update { current ->
                    current.copy(
                        downloadProgress = download.progress,
                        importing = download.progress.containsKey(ModelManager.IMPORTED_MODEL_ID),
                        message = download.message ?: current.message,
                    )
                }
                if (download.revision != lastDownloadRevision) {
                    lastDownloadRevision = download.revision
                    refresh()
                }
            }
        }
    }

    fun refresh() {
        val hasModel = ModelManager.hasModel(app)
        val installedModels = ModelCatalog.models
            .filter { ModelManager.isInstalled(app, it) }
            .mapTo(mutableSetOf()) { it.id }
        if (ModelManager.isImportedInstalled(app)) {
            installedModels.add(ModelManager.IMPORTED_MODEL_ID)
        }
        val installedStt = VoiceModelCatalog.sttModels
            .filter { VoiceModelManager.isInstalled(app, it) }
            .mapTo(mutableSetOf()) { it.id }
        val installedTts = VoiceModelCatalog.ttsModels
            .filter { VoiceModelManager.isInstalled(app, it) }
            .mapTo(mutableSetOf()) { it.id }
        _uiState.update {
            it.copy(
                hasModel = hasModel,
                installedModelIds = installedModels,
                selectedModelId = Prefs.selectedModelId,
                installedSttModelIds = installedStt,
                installedTtsModelIds = installedTts,
                selectedSttModelId = Prefs.selectedSttModelId,
                selectedTtsModelId = Prefs.selectedTtsModelId,
            )
        }
    }

    fun selectModel(option: ModelOption) {
        if (_uiState.value.downloadProgress.containsKey(option.id)) return
        if (ModelManager.isInstalled(app, option)) {
            selectLlm(option)
            return
        }
        val initialSelection = Prefs.selectedModelId
        DownloadCenter.start(
            id = option.id,
            name = option.name,
            onSuccess = {
                if (Prefs.selectedModelId == initialSelection) selectLlm(option)
            },
            operation = { progress -> ModelManager.download(app, option, progress) },
        )
    }

    private fun selectLlm(option: ModelOption) {
        Prefs.selectedModelId = option.id
        Prefs.backend = option.backend
        Prefs.modelUrl = option.url
        LlmEngine.close()
        refresh()
        _uiState.update { it.copy(message = "${option.name} selected") }
    }

    fun selectVoiceModel(option: VoiceModelOption) {
        if (_uiState.value.downloadProgress.containsKey(option.id)) return
        if (VoiceModelManager.isInstalled(app, option)) {
            VoiceModelManager.select(option)
            refresh()
            _uiState.update {
                it.copy(
                    message = when (option.engine) {
                        VoiceModelEngine.STT -> "${option.name} selected for speech recognition"
                        VoiceModelEngine.TTS -> "${option.name} selected for spoken replies"
                    },
                )
            }
            return
        }
        val initialSelection = when (option.engine) {
            VoiceModelEngine.STT -> Prefs.selectedSttModelId
            VoiceModelEngine.TTS -> Prefs.selectedTtsModelId
        }
        DownloadCenter.start(
            id = option.id,
            name = option.name,
            onSuccess = {
                val currentSelection = when (option.engine) {
                    VoiceModelEngine.STT -> Prefs.selectedSttModelId
                    VoiceModelEngine.TTS -> Prefs.selectedTtsModelId
                }
                if (currentSelection == initialSelection) VoiceModelManager.select(option)
            },
            operation = { progress -> VoiceModelManager.download(app, option, progress) },
        )
    }

    fun deleteVoiceModel(option: VoiceModelOption) {
        if (_uiState.value.downloadProgress.containsKey(option.id)) return
        VoiceModelManager.delete(app, option)
        refresh()
    }

    fun importModel(uri: Uri) {
        if (_uiState.value.importing) return
        val initialSelection = Prefs.selectedModelId
        DownloadCenter.start(
            id = ModelManager.IMPORTED_MODEL_ID,
            name = "model",
            operationName = "Import",
            onSuccess = {
                if (Prefs.selectedModelId == initialSelection) {
                    Prefs.selectedModelId = ModelManager.IMPORTED_MODEL_ID
                    Prefs.modelUrl = ""
                    LlmEngine.close()
                }
            },
            operation = { ModelManager.import(app, uri) },
        )
    }

    fun testModel() {
        val state = _uiState.value
        if (!state.hasModel || state.testing ||
            state.downloadProgress.containsKey(state.selectedModelId)
        ) {
            return
        }
        testJob = viewModelScope.launch {
            var generation: Generation? = null
            _uiState.update { it.copy(testing = true, testResult = null, message = "Loading model…") }
            try {
                LlmEngine.ensureLoaded(app)
                _uiState.update { it.copy(message = "Generating a local test response…") }
                val currentGeneration = LlmEngine.startGeneration("Say hello in one short sentence.")
                generation = currentGeneration
                testGeneration = currentGeneration
                val result = StringBuilder()
                currentGeneration.text().collect { result.append(it) }
                testGeneration = null
                _uiState.update {
                    it.copy(testResult = result.toString(), message = "Local model test complete")
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(message = "Generation stopped") }
                throw e
            } catch (t: Throwable) {
                _uiState.update { it.copy(message = "Model test failed: ${t.message ?: "unknown error"}") }
            } finally {
                if (testGeneration === generation) testGeneration = null
                _uiState.update { it.copy(testing = false) }
            }
        }
    }

    fun stopGeneration() {
        if (!_uiState.value.testing) return
        val generation = testGeneration
        testGeneration = null
        generation?.cancel()
        testJob?.cancel()
        testJob = null
        _uiState.update { it.copy(testing = false, message = "Generation stopped") }
    }

    override fun onCleared() {
        testGeneration?.cancel()
        testJob?.cancel()
        super.onCleared()
    }
}
