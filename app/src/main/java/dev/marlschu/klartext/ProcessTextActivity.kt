package dev.marlschu.klartext

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class ProcessTextActivity : ComponentActivity() {

    private val viewModel: ProcessTextViewModel by viewModels()
    private var themeMode by mutableStateOf(Prefs.themeMode)
    private var dynamicColor by mutableStateOf(Prefs.dynamicColor)
    private var amoledDark by mutableStateOf(Prefs.amoledDark)
    private var reducedMotion by mutableStateOf(Prefs.reducedMotion)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        val readOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        setContent {
            KlarTextTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                amoledDark = amoledDark,
                reducedMotion = reducedMotion,
            ) {
                ProcessTextScreen(
                    viewModel = viewModel,
                    selectedText = selectedText,
                    readOnly = readOnly,
                    onClose = { finish() },
                    onCopy = { text ->
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("klartext.", text))
                        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
                    },
                    onReplace = { text ->
                        setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, text))
                        finish()
                    },
                    onOpenMain = {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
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
    }
}

@Composable
fun ProcessTextScreen(
    viewModel: ProcessTextViewModel,
    selectedText: String,
    readOnly: Boolean,
    onClose: () -> Unit,
    onCopy: (String) -> Unit,
    onReplace: (String) -> Unit,
    onOpenMain: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val languages = remember {
        listOf(
            "German", "English", "French", "Spanish", "Italian", "Portuguese",
            "Dutch", "Polish", "Turkish", "Russian", "Arabic", "Hindi",
            "Chinese", "Japanese", "Korean",
        )
    }
    var languageMenu by remember { mutableStateOf(false) }

    LaunchedEffect(selectedText, readOnly) {
        viewModel.initialize(selectedText, readOnly)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            ),
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {},
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Surface(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                ) {}
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BrandText(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        BrandText(
                            text = stringResource(R.string.process_sheet_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.modelName.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            BrandText(
                                text = "${state.modelName} · ${state.backend}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.voice_close),
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                BrandText(
                                    text = stringResource(R.string.selected_text),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                BrandText(
                                    text = state.selectedText.ifBlank { stringResource(R.string.no_text) },
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }
                    }

                    if (!state.hasModel) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        BrandText(
                                            text = stringResource(R.string.no_model_popup),
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Button(
                                        onClick = onOpenMain,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        BrandText(stringResource(R.string.open_klartext))
                                    }
                                }
                            }
                        }
                    } else if (state.selectedText.isNotBlank()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedButton(
                                        onClick = { languageMenu = true },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        BrandText("${stringResource(R.string.language)}: ${state.targetLanguage}")
                                    }
                                    DropdownMenu(
                                        expanded = languageMenu,
                                        onDismissRequest = { languageMenu = false },
                                    ) {
                                        languages.forEach { language ->
                                            DropdownMenuItem(
                                                text = { BrandText(language) },
                                                onClick = {
                                                    viewModel.setTargetLanguage(language)
                                                    languageMenu = false
                                                },
                                            )
                                        }
                                    }
                                }
                                FilterChip(
                                    selected = state.thinkingEnabled,
                                    onClick = viewModel::toggleThinking,
                                    enabled = !state.busy,
                                    label = {
                                        BrandText(
                                            stringResource(
                                                if (state.thinkingEnabled) R.string.thinking_on
                                                else R.string.thinking_off
                                            ),
                                        )
                                    },
                                )
                            }
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(Prompts.Action.entries) { action ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.run(action) },
                                        enabled = !state.busy,
                                        label = { BrandText(action.label) },
                                    )
                                }
                            }
                        }
                    }

                    if (state.busy) {
                        item {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 3.dp,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    BrandText(
                                        if (state.status == ProcessStatus.LOADING) {
                                            stringResource(R.string.loading)
                                        } else {
                                            stringResource(R.string.thinking)
                                        },
                                    )
                                }
                                OutlinedButton(
                                    onClick = viewModel::stopGeneration,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    BrandText(stringResource(R.string.stop_generation))
                                }
                            }
                        }
                    }

                    if (state.error != null) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                BrandText(
                                    text = stringResource(R.string.error, state.error.orEmpty()),
                                    modifier = Modifier.padding(18.dp),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    if (state.result.isNotBlank()) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    BrandText(
                                        text = stringResource(R.string.result),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    BrandText(
                                        text = state.result,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                            }
                        }

                        if (state.lastAction == Prompts.Action.EXPLAIN) {
                            item {
                                Column {
                                    OutlinedButton(
                                        onClick = {
                                            if (state.speaking) viewModel.stopSpeaking()
                                            else viewModel.speakResult()
                                        },
                                        enabled = !state.busy,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            if (state.speaking) Icons.Filled.Stop
                                            else Icons.Filled.VolumeUp,
                                            contentDescription = null,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        BrandText(
                                            stringResource(
                                                if (state.speaking) R.string.stop_speaking
                                                else R.string.talk_out_loud
                                            ),
                                        )
                                    }
                                    if (state.speechError != null) {
                                        BrandText(
                                            text = state.speechError.orEmpty(),
                                            modifier = Modifier.padding(top = 8.dp),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onCopy(state.result) },
                                    enabled = !state.busy,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    BrandText(stringResource(R.string.copy))
                                }
                                if (!state.readOnly) {
                                    Button(
                                        onClick = { onReplace(state.result) },
                                        enabled = !state.busy,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        BrandText(stringResource(R.string.replace))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
