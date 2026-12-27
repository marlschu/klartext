package dev.marlschu.klartext

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun VoiceAssistantScreen(
    controller: VoiceAssistantController,
    onClose: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val state by controller.state.collectAsState()
    val listState = rememberLazyListState()
    var visible by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("") }
    val submitPrompt: () -> Unit = {
        if (prompt.isNotBlank() && state.status != VoiceStatus.THINKING) {
            controller.sendMessage(prompt)
            prompt = ""
        }
    }
    LaunchedEffect(Unit) { visible = true }
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    KlarTextTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        ) {
            AnimatedVisibility(
                visible = visible,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.56f),
                enter = fadeIn() + slideInVertically { height -> height / 3 },
                exit = fadeOut() + slideOutVertically { height -> height / 3 },
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {},
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 16.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(40.dp)
                                .height(4.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        ) {}
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BrandText(
                                    text = stringResource(R.string.voice_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                BrandText(
                                    text = stringResource(R.string.voice_floating_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = onOpenSetup) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = stringResource(R.string.voice_open_setup),
                                )
                            }
                            IconButton(onClick = controller::toggleVoiceReplies) {
                                Icon(
                                    if (state.voiceReplies) Icons.Filled.VolumeUp
                                    else Icons.Filled.VolumeOff,
                                    contentDescription = stringResource(
                                        if (state.voiceReplies) R.string.voice_mute
                                        else R.string.voice_unmute
                                    ),
                                )
                            }
                            IconButton(onClick = onClose) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.voice_close),
                                )
                            }
                        }

                        if (state.messages.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Filled.Mic,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    BrandText(
                                        text = stringResource(R.string.voice_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(state.messages, key = { it.id }) { message ->
                                    VoiceMessageBubble(message)
                                }
                            }
                        }

                        if (state.partialText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            BrandText(
                                text = state.partialText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        when (state.status) {
                            VoiceStatus.THINKING,
                            VoiceStatus.LISTENING,
                            VoiceStatus.SPEAKING,
                            -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            else -> Unit
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BrandText(
                                text = when (state.status) {
                                    VoiceStatus.IDLE -> stringResource(R.string.voice_idle)
                                    VoiceStatus.LISTENING -> stringResource(R.string.voice_listening)
                                    VoiceStatus.THINKING -> stringResource(R.string.voice_thinking)
                                    VoiceStatus.SPEAKING -> stringResource(R.string.voice_speaking)
                                    VoiceStatus.ERROR -> state.error.orEmpty()
                                },
                                color = if (state.status == VoiceStatus.ERROR) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            FilterChip(
                                selected = state.thinkingEnabled,
                                onClick = controller::toggleThinking,
                                enabled = state.status != VoiceStatus.THINKING,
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

                        if (state.status == VoiceStatus.ERROR) {
                            TextButton(onClick = onOpenSetup) {
                                BrandText(stringResource(R.string.voice_open_setup))
                            }
                        }
                        if (!state.voiceReplies) {
                            BrandText(
                                text = stringResource(R.string.voice_replies_muted),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        TextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                BrandText(
                                    stringResource(R.string.voice_prompt_hint),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                IconButton(
                                    onClick = controller::toggleMicrophone,
                                    enabled = state.status != VoiceStatus.THINKING,
                                ) {
                                    Icon(
                                        if (state.status == VoiceStatus.LISTENING) {
                                            Icons.Filled.Stop
                                        } else {
                                            Icons.Filled.Mic
                                        },
                                        contentDescription = stringResource(
                                            if (state.status == VoiceStatus.LISTENING) {
                                                R.string.stop_listening
                                            } else {
                                                R.string.voice_microphone
                                            }
                                        ),
                                    )
                                }
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (state.status == VoiceStatus.THINKING) {
                                            controller.stop()
                                        } else {
                                            submitPrompt()
                                        }
                                    },
                                    enabled = state.status == VoiceStatus.THINKING || prompt.isNotBlank(),
                                ) {
                                    Icon(
                                        if (state.status == VoiceStatus.THINKING) {
                                            Icons.Filled.Stop
                                        } else {
                                            Icons.Filled.Send
                                        },
                                        contentDescription = stringResource(
                                            if (state.status == VoiceStatus.THINKING) {
                                                R.string.stop_generation
                                            } else {
                                                R.string.send
                                            }
                                        ),
                                    )
                                }
                            },
                            singleLine = true,
                            shape = CircleShape,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitPrompt() }),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceMessageBubble(message: VoiceMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (message.isUser) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(0.88f),
        ) {
            BrandText(
                text = message.text,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
