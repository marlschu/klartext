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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File

object LlmEngine {

    private const val TAG = "LlmEngine"

    private var engine: Engine? = null
    private var loadedKey: String? = null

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

    fun generate(prompt: String): Flow<String> = flow {
        val currentEngine = engine ?: throw IllegalStateException("Engine not loaded")
        val config = ConversationConfig(
            samplerConfig = SamplerConfig(topK = 20, topP = 0.95, temperature = 0.3),
        )
        val conversation = currentEngine.createConversation(config)
        try {
            conversation.sendMessageStream(prompt).collect { msg: Message ->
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
        loadedKey = null
    }

    private fun modelKey(model: File, backend: String): String =
        "${model.absolutePath}:${model.lastModified()}:${model.length()}:$backend"
}
