package dev.marlschu.klartext

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class SettingsActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var themeMode by mutableStateOf(Prefs.themeMode)
    private var dynamicColor by mutableStateOf(Prefs.dynamicColor)
    private var amoledDark by mutableStateOf(Prefs.amoledDark)
    private var reducedMotion by mutableStateOf(Prefs.reducedMotion)
    private var thinkingEnabled by mutableStateOf(Prefs.thinkingEnabled)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KlarTextTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                amoledDark = amoledDark,
                reducedMotion = reducedMotion,
            ) {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { finish() },
                    onDeleteModel = {
                        LlmEngine.close()
                        ModelManager.delete(this)
                        finish()
                    },
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                    amoledDark = amoledDark,
                    reducedMotion = reducedMotion,
                    thinkingEnabled = thinkingEnabled,
                    onThemeModeChange = {
                        themeMode = it
                        Prefs.themeMode = it
                    },
                    onDynamicColorChange = {
                        dynamicColor = it
                        Prefs.dynamicColor = it
                    },
                    onAmoledDarkChange = {
                        amoledDark = it
                        Prefs.amoledDark = it
                    },
                    onReducedMotionChange = {
                        reducedMotion = it
                        Prefs.reducedMotion = it
                    },
                    onThinkingEnabledChange = {
                        thinkingEnabled = it
                        Prefs.thinkingEnabled = it
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        themeMode = Prefs.themeMode
        dynamicColor = Prefs.dynamicColor
        amoledDark = Prefs.amoledDark
        reducedMotion = Prefs.reducedMotion
        thinkingEnabled = Prefs.thinkingEnabled
        viewModel.refresh()
    }
}

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onDeleteModel: () -> Unit,
    themeMode: AppThemeMode,
    dynamicColor: Boolean,
    amoledDark: Boolean,
    reducedMotion: Boolean,
    thinkingEnabled: Boolean,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onAmoledDarkChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onThinkingEnabledChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val languages = remember {
        listOf(
            "German", "English", "French", "Spanish", "Italian", "Portuguese",
            "Dutch", "Polish", "Turkish", "Russian", "Arabic", "Hindi",
            "Chinese", "Japanese", "Korean",
        )
    }
    var targetLanguage by remember { mutableStateOf(Prefs.targetLanguage) }
    var backend by remember { mutableStateOf(Prefs.backend) }
    var voiceReplies by remember { mutableStateOf(Prefs.voiceReplies) }
    var speakExplanations by remember { mutableStateOf(Prefs.speakExplanations) }
    var voiceSpeed by remember { mutableStateOf(Prefs.voiceSpeed) }
    var languageMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val systemDark = isSystemInDarkTheme()
    val darkActive = themeMode == AppThemeMode.DARK ||
        (themeMode == AppThemeMode.SYSTEM && systemDark)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { BrandText(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { scaffoldPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column {
                    BrandText(
                        text = stringResource(R.string.appearance),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    BrandText(
                        text = stringResource(R.string.appearance_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Column {
                    BrandText(
                        text = stringResource(R.string.theme_mode),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { option ->
                            FilterChip(
                                selected = themeMode == option,
                                onClick = { onThemeModeChange(option) },
                                label = {
                                    BrandText(
                                        stringResource(
                                            when (option) {
                                                AppThemeMode.SYSTEM -> R.string.theme_system
                                                AppThemeMode.LIGHT -> R.string.theme_light
                                                AppThemeMode.DARK -> R.string.theme_dark
                                            },
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.material_you),
                    description = stringResource(R.string.material_you_description),
                    checked = dynamicColor,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    onCheckedChange = onDynamicColorChange,
                )
            }

            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.amoled_dark),
                    description = stringResource(R.string.amoled_dark_description),
                    checked = amoledDark,
                    enabled = darkActive,
                    onCheckedChange = onAmoledDarkChange,
                )
            }

            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.reduced_motion),
                    description = stringResource(R.string.reduced_motion_description),
                    checked = reducedMotion,
                    onCheckedChange = onReducedMotionChange,
                )
            }

            item {
                Column {
                    BrandText(
                        text = stringResource(R.string.target_language),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box {
                        OutlinedButton(onClick = { languageMenu = true }) {
                            BrandText(targetLanguage)
                        }
                        DropdownMenu(
                            expanded = languageMenu,
                            onDismissRequest = { languageMenu = false },
                        ) {
                            languages.forEach { language ->
                                DropdownMenuItem(
                                    text = { BrandText(language) },
                                    onClick = {
                                        targetLanguage = language
                                        Prefs.targetLanguage = language
                                        languageMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column {
                    BrandText(
                        text = stringResource(R.string.backend),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("CPU", "GPU").forEach { option ->
                            FilterChip(
                                selected = backend == option,
                                onClick = {
                                    if (backend != option) {
                                        backend = option
                                        Prefs.backend = option
                                        LlmEngine.close()
                                    }
                                },
                                label = { BrandText(option) },
                            )
                        }
                    }
                }
            }

            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.thinking_mode),
                    description = stringResource(R.string.thinking_mode_description),
                    checked = thinkingEnabled,
                    onCheckedChange = onThinkingEnabledChange,
                )
            }

            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.voice_replies),
                    description = stringResource(R.string.voice_replies_description),
                    checked = voiceReplies,
                    onCheckedChange = {
                        voiceReplies = it
                        Prefs.voiceReplies = it
                    },
                )
            }

            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.speak_explanations),
                    description = stringResource(R.string.speak_explanations_description),
                    checked = speakExplanations,
                    onCheckedChange = {
                        speakExplanations = it
                        Prefs.speakExplanations = it
                    },
                )
            }

            item {
                Column {
                    BrandText(
                        text = stringResource(R.string.voice_speed),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    BrandText(
                        text = stringResource(R.string.voice_speed_value, voiceSpeed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = voiceSpeed,
                        onValueChange = {
                            voiceSpeed = it
                            Prefs.voiceSpeed = it
                        },
                        valueRange = 0.7f..1.3f,
                        steps = 5,
                    )
                }
            }

            item {
                BrandText(
                    text = stringResource(R.string.tts_language_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                OutlinedButton(
                    onClick = { AssistantRole.openSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BrandText(stringResource(R.string.assistant_settings))
                }
            }

            item {
                Button(
                    onClick = { confirmDelete = true },
                    enabled = state.hasModel &&
                        !state.downloadProgress.containsKey(state.selectedModelId),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    BrandText(stringResource(R.string.delete_model))
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { BrandText(stringResource(R.string.delete_model)) },
            text = { BrandText(stringResource(R.string.delete_model_confirmation)) },
            confirmButton = {
                TextButton(
                    onClick = onDeleteModel,
                    enabled = state.hasModel &&
                        !state.downloadProgress.containsKey(state.selectedModelId),
                ) {
                    BrandText(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    BrandText(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BrandText(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            BrandText(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}
