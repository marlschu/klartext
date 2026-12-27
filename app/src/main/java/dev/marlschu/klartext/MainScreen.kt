package dev.marlschu.klartext

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    capabilities: VoiceCapabilities,
    onImport: () -> Unit,
    onGrantMicrophone: () -> Unit,
    onAssistant: () -> Unit,
    onSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { BrandText(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.settings),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { scaffoldPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        BrandText(
                            text = stringResource(R.string.main_tagline),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        BrandText(
                            text = stringResource(R.string.main_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusChip(stringResource(R.string.on_device))
                            StatusChip(stringResource(R.string.no_cloud))
                        }
                    }
                }
            }

            if (state.message != null) {
                item {
                    Card {
                        Column(modifier = Modifier.padding(16.dp)) {
                            BrandText(state.message.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                            if (state.testing || state.downloadProgress.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            item {
                Column {
                    BrandText(
                        text = stringResource(R.string.models_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    BrandText(
                        text = stringResource(R.string.models_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(state.models, key = { it.id }) { option ->
                ModelCard(
                    option = option,
                    state = state,
                    onSelect = { viewModel.selectModel(option) },
                )
            }

            item {
                OutlinedButton(
                    onClick = onImport,
                    enabled = !state.importing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.importing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                    }
                    Spacer(Modifier.width(8.dp))
                    BrandText(stringResource(R.string.import_model))
                }
                BrandText(
                    text = stringResource(R.string.keep_open),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            item {
                Button(
                    onClick = {
                        if (state.testing) viewModel.stopGeneration() else viewModel.testModel()
                    },
                    enabled = state.testing || (
                        state.hasModel &&
                            !state.downloadProgress.containsKey(state.selectedModelId)
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BrandText(
                        if (state.testing) stringResource(R.string.stop_generation)
                        else stringResource(R.string.test_model),
                    )
                }
                if (state.testResult != null) {
                    Card(modifier = Modifier.padding(top = 12.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            BrandText(
                                text = stringResource(R.string.local_test_result),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Spacer(Modifier.height(4.dp))
                            BrandText(state.testResult.orEmpty())
                        }
                    }
                }
            }

            item {
                VoiceModelSectionHeader(
                    title = stringResource(R.string.stt_models_title),
                    subtitle = stringResource(R.string.stt_models_subtitle),
                )
            }

            items(state.sttModels, key = { it.id }) { option ->
                VoiceModelCard(
                    option = option,
                    installed = state.installedSttModelIds.contains(option.id),
                    selected = state.selectedSttModelId == option.id,
                    downloading = state.downloadProgress.containsKey(option.id),
                    progress = state.downloadProgress[option.id] ?: 0,
                    enabled = !state.downloadProgress.containsKey(option.id),
                    onSelect = { viewModel.selectVoiceModel(option) },
                )
            }

            item {
                VoiceModelSectionHeader(
                    title = stringResource(R.string.tts_models_title),
                    subtitle = stringResource(R.string.tts_models_subtitle),
                )
            }

            items(state.ttsModels, key = { it.id }) { option ->
                VoiceModelCard(
                    option = option,
                    installed = state.installedTtsModelIds.contains(option.id),
                    selected = state.selectedTtsModelId == option.id,
                    downloading = state.downloadProgress.containsKey(option.id),
                    progress = state.downloadProgress[option.id] ?: 0,
                    enabled = !state.downloadProgress.containsKey(option.id),
                    onSelect = { viewModel.selectVoiceModel(option) },
                )
            }

            item {
                AssistantCard(
                    capabilities = capabilities,
                    onAssistant = onAssistant,
                    onGrantMicrophone = onGrantMicrophone,
                )
            }

            item {
                BrandText(
                    text = stringResource(R.string.privacy_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatusChip(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    ) {
        BrandText(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun ModelCard(
    option: ModelOption,
    state: MainUiState,
    onSelect: () -> Unit,
) {
    val installed = state.installedModelIds.contains(option.id)
    val selected = installed && state.selectedModelId == option.id
    val downloading = state.downloadProgress.containsKey(option.id)
    val progress = state.downloadProgress[option.id] ?: 0
    Card {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandText(
                    text = option.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                val statusLabel = when {
                    selected -> stringResource(R.string.selected)
                    installed -> stringResource(R.string.installed)
                    option.recommended -> stringResource(R.string.recommended)
                    else -> null
                }
                if (statusLabel != null) {
                    AssistChip(onClick = {}, label = { BrandText(statusLabel) })
                }
            }
            Spacer(Modifier.height(8.dp))
            BrandText(
                text = option.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            BrandText(
                text = "${option.sizeLabel} · ${option.backend}",
                style = MaterialTheme.typography.labelLarge,
            )
            if (downloading) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                BrandText(
                    text = "$progress%",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onSelect,
                enabled = !downloading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    if (installed) Icons.Filled.Check else Icons.Filled.Download,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                BrandText(
                    when {
                        downloading -> stringResource(R.string.downloading)
                        selected -> stringResource(R.string.selected)
                        installed -> stringResource(R.string.use_model)
                        else -> stringResource(R.string.download)
                    },
                )
            }
        }
    }
}

@Composable
private fun AssistantCard(
    capabilities: VoiceCapabilities,
    onAssistant: () -> Unit,
    onGrantMicrophone: () -> Unit,
) {
    Card {
        Column(modifier = Modifier.padding(20.dp)) {
            BrandText(
                text = stringResource(R.string.assistant_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            BrandText(
                text = stringResource(R.string.assistant_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            CapabilityRow(
                label = stringResource(R.string.voice_android_version),
                available = capabilities.apiSupported,
            )
            CapabilityRow(
                label = stringResource(R.string.offline_recognition),
                available = capabilities.recognitionAvailable,
            )
            CapabilityRow(
                label = stringResource(R.string.offline_tts),
                available = capabilities.offlineTtsAvailable,
            )
            CapabilityRow(
                label = stringResource(
                    if (capabilities.microphoneGranted) R.string.microphone_granted
                    else R.string.grant_microphone,
                ),
                available = capabilities.microphoneGranted,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAssistant, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Mic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                BrandText(
                    if (capabilities.assistantHeld) stringResource(R.string.assistant_enabled)
                    else stringResource(R.string.setup_assistant),
                )
            }
            if (!capabilities.microphoneGranted) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onGrantMicrophone, modifier = Modifier.fillMaxWidth()) {
                    BrandText(stringResource(R.string.grant_microphone))
                }
            }
            Spacer(Modifier.height(8.dp))
            BrandText(
                text = stringResource(
                    if (capabilities.isReady) R.string.voice_ready else R.string.voice_not_ready,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = if (capabilities.isReady) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CapabilityRow(label: String, available: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (available) Icons.Filled.Check else Icons.Filled.Mic,
            contentDescription = null,
            tint = if (available) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        BrandText(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        BrandText(
            text = stringResource(if (available) R.string.available else R.string.unavailable),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
