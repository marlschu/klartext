package dev.marlschu.klartext

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Singleton wrapper around the LiteRT-LM engine running a local Gemma model.
 * The model is loaded once and kept in memory for fast popups.
 */
object LlmEngine {

    private const val TAG = "LlmEngine"

    private var engine: Engine? = null
    private var loadedPath: String? = null

    val isLoaded: Boolean get() = engine != null

    suspend fun ensureLoaded(ctx: Context) = withContext(Dispatchers.Default) {
        ensureLoadedBlocking(ctx)
    }

    @Synchronized
    private fun ensureLoadedBlocking(ctx: Context) {
        val model = ModelManager.modelFile(ctx)
        if (engine != null && loadedPath == model.absolutePath) return
        if (!model.exists()) {
            throw IllegalStateException("No model installed. Open KlarText to download one.")
        }

        close()

        val backend = when (Prefs.backend) {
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
        loadedPath = model.absolutePath
    }

    /**
     * Runs one prompt and streams partial results.
     * Each call uses a fresh conversation so actions never bleed context.
     * The conversation stays open until the flow completes or is cancelled.
     */
    fun generate(prompt: String): Flow<String> = flow {
        val engine = this@LlmEngine.engine
            ?: throw IllegalStateException("Engine not loaded")

        val config = ConversationConfig(
            samplerConfig = SamplerConfig(topK = 20, topP = 0.95, temperature = 0.3),
        )

        val conversation = engine.createConversation(config)
        try {
            conversation.sendMessageStream(prompt).collect { msg: Message ->
                // The last message of a turn carries only finishReason, no content.
                if (msg.finishReason == null) {
                    emit(msg.toString())
                }
            }
        } finally {
            conversation.close()
        }
    }.flowOn(Dispatchers.Default)

    @Synchronized
    fun close() {
        engine?.close()
        engine = null
        loadedPath = null
    }
}
