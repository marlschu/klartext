package dev.marlschu.klartext

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun VoiceAssistantScreen(
    controller: VoiceAssistantController,
    onClose: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val state by controller.state.collectAsState()
    KlarTextTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.38f))
                .clickable { onClose() },
        ) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {},
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.voice_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onClose) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.voice_close))
                        }
                    }

                    if (state.messages.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(state.messages, key = { it.id }) { message ->
                                VoiceMessageBubble(message)
                            }
                        }
                    }

                    if (state.partialText.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = state.partialText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    when (state.status) {
                        VoiceStatus.THINKING -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        VoiceStatus.LISTENING -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        else -> Unit
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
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
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (state.status == VoiceStatus.ERROR) {
                        TextButton(onClick = onOpenSetup) {
                            Text(stringResource(R.string.voice_open_setup))
                        }
                    }
                    if (!Prefs.voiceReplies) {
                        Text(
                            text = stringResource(R.string.voice_replies_muted),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    FloatingActionButton(
                        onClick = controller::toggleMicrophone,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        containerColor = if (state.status == VoiceStatus.LISTENING) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ) {
                        Icon(
                            if (state.status == VoiceStatus.LISTENING) Icons.Filled.Stop
                            else Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.voice_listening),
                            modifier = Modifier.size(28.dp),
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
            modifier = Modifier.width(280.dp),
        ) {
            Text(
                text = message.text,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
