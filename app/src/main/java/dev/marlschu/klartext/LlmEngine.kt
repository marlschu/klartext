package dev.marlschu.klartext

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.NoRepeatNgramConfig
import com.google.ai.edge.litertlm.RepetitionPenaltyConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File

object LlmEngine {

    private const val TAG = "LlmEngine"

    private var engine: Engine? = null
    private var loadedKey: String? = null
    private val activeGenerations = mutableSetOf<Generation>()

    val isLoaded: Boolean get() = engine != null

    suspend fun ensureLoaded(ctx: Context) = withContext(Dispatchers.Default) {
        ensureLoadedBlocking(ctx)
    }

    @Synchronized
    private fun ensureLoadedBlocking(ctx: Context) {
        val model = ModelManager.modelFile(ctx)
        if (!model.exists()) {
            throw IllegalStateException("No model installed. Open klartext. to download one.")
        }
        val backendName = Prefs.backend
        val key = modelKey(model, backendName)
        if (engine != null && loadedKey == key) return

        close()
        val backend = when (backendName) {
            "GPU" -> Backend.GPU()
            else -> Backend.CPU()
        }
        val config = EngineConfig(
            modelPath = model.absolutePath,
            backend = backend,
            cacheDir = ctx.cacheDir.absolutePath,
        )
        Log.i(TAG, "Loading model ${model.absolutePath} on $backend")
        engine = Engine(config).also { it.initialize() }
        loadedKey = key
    }

    @Synchronized
    fun startGeneration(prompt: String): Generation {
        val currentEngine = engine ?: throw IllegalStateException("Engine not loaded")
        val thinkingEnabled = Prefs.thinkingEnabled
        val catalogModel = ModelCatalog.byId(Prefs.selectedModelId)
        val configureThinking = thinkingEnabled ||
            catalogModel?.id?.startsWith("gemma4_") == true
        val config = ConversationConfig(
            systemInstruction = Contents.of(
                "You are klartext. Follow the user's instructions exactly, avoid repetition, " +
                    "and do not emit special tokens or markup unless requested.",
            ),
            samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7),
            maxOutputToken = if (thinkingEnabled) 2048 else 1024,
            thinkingConfig = if (configureThinking) {
                ThinkingConfig(
                    enableThinking = thinkingEnabled,
                    thinkingTokenBudget = if (thinkingEnabled) 512 else 0,
                )
            } else {
                null
            },
        )
        val generation = Generation(
            conversation = currentEngine.createConversation(config),
            prompt = prompt,
            repetitionPenaltyConfig = RepetitionPenaltyConfig(
                repetitionPenalty = 1.15f,
                presencePenalty = 0.1f,
                frequencyPenalty = 0.2f,
                windowSize = 128,
            ),
            noRepeatNgramConfig = NoRepeatNgramConfig(
                noRepeatNgramSize = 3,
                windowSize = 128,
            ),
        )
        activeGenerations.add(generation)
        return generation
    }

    @Synchronized
    internal fun generationClosed(generation: Generation) {
        activeGenerations.remove(generation)
    }

    fun close() {
        val currentEngine: Engine?
        val generations: List<Generation>
        synchronized(this) {
            currentEngine = engine
            generations = activeGenerations.toList()
            activeGenerations.clear()
            engine = null
            loadedKey = null
        }
        generations.forEach { generation ->
            generation.cancel()
            generation.close()
        }
        currentEngine?.close()
    }

    private fun modelKey(model: File, backend: String): String =
        "${model.absolutePath}:${model.lastModified()}:${model.length()}:$backend"
}

class Generation internal constructor(
    private val conversation: Conversation,
    private val prompt: String,
    private val repetitionPenaltyConfig: RepetitionPenaltyConfig,
    private val noRepeatNgramConfig: NoRepeatNgramConfig,
) {
    fun text(): Flow<String> = flow {
        try {
            conversation.sendMessageStream(
                text = prompt,
                repetitionPenaltyConfig = repetitionPenaltyConfig,
                noRepeatNgramConfig = noRepeatNgramConfig,
            ).collect { msg: Message ->
                if (msg.finishReason == null) {
                    emit(msg.toString())
                }
            }
        } finally {
            close()
        }
    }.flowOn(Dispatchers.Default)

    fun cancel() {
        runCatching { conversation.cancelProcess() }
    }

    internal fun close() {
        runCatching { conversation.close() }
        LlmEngine.generationClosed(this)
    }
}
