package dev.marlschu.klartext

import java.util.Locale

enum class VoiceModelEngine {
    STT,
    TTS,
}

enum class VoiceModelTier(val label: String) {
    LOW("Low"),
    MID("Mid"),
    HIGH("High"),
}

data class VoiceModelFile(
    val path: String,
    val url: String,
)

data class VoiceModelOption(
    val id: String,
    val engine: VoiceModelEngine,
    val tier: VoiceModelTier,
    val name: String,
    val description: String,
    val sizeLabel: String,
    val files: List<VoiceModelFile>,
    val modelFile: String = "",
    val encoderFile: String = "",
    val decoderFile: String = "",
    val tokensFile: String = "",
    val speakerId: Int = 0,
    val recommended: Boolean = false,
)

object VoiceModelCatalog {
    const val defaultSttId = "whisper_small_int8"
    const val defaultTtsId = "kokoro_v11_full"

    private const val MODEL_ROOT = "https://huggingface.co/csukuangfj"

    private fun file(repository: String, path: String) = VoiceModelFile(
        path = path,
        url = "$MODEL_ROOT/$repository/resolve/main/$path",
    )

    private fun whisper(
        prefix: String,
        tier: VoiceModelTier,
        name: String,
        description: String,
        sizeLabel: String,
        recommended: Boolean = false,
    ): VoiceModelOption {
        val repository = "sherpa-onnx-whisper-$prefix"
        return VoiceModelOption(
            id = "whisper_${prefix}_int8",
            engine = VoiceModelEngine.STT,
            tier = tier,
            name = name,
            description = description,
            sizeLabel = sizeLabel,
            files = listOf(
                file(repository, "$prefix-encoder.int8.onnx"),
                file(repository, "$prefix-decoder.int8.onnx"),
                file(repository, "$prefix-tokens.txt"),
            ),
            encoderFile = "$prefix-encoder.int8.onnx",
            decoderFile = "$prefix-decoder.int8.onnx",
            tokensFile = "$prefix-tokens.txt",
            recommended = recommended,
        )
    }

    private fun kokoro(
        id: String,
        repository: String,
        tier: VoiceModelTier,
        name: String,
        description: String,
        sizeLabel: String,
        modelFile: String,
        recommended: Boolean = false,
    ): VoiceModelOption = VoiceModelOption(
        id = id,
        engine = VoiceModelEngine.TTS,
        tier = tier,
        name = name,
        description = description,
        sizeLabel = sizeLabel,
        files = listOf(
            file(repository, modelFile),
            file(repository, "voices.bin"),
            file(repository, "tokens.txt"),
            file(repository, "lexicon-us-en.txt"),
            file(repository, "lexicon-gb-en.txt"),
            file(repository, "lexicon-zh.txt"),
            file(repository, "phone-zh.fst"),
            file(repository, "date-zh.fst"),
            file(repository, "number-zh.fst"),
            file(repository, "LICENSE"),
        ),
        modelFile = modelFile,
        tokensFile = "tokens.txt",
        recommended = recommended,
    )

    val sttModels = listOf(
        whisper(
            prefix = "tiny",
            tier = VoiceModelTier.LOW,
            name = "Whisper Tiny",
            description = "Multilingual int8 · smallest and fastest tier for basic offline dictation.",
            sizeLabel = "~104 MB download",
        ),
        whisper(
            prefix = "base",
            tier = VoiceModelTier.MID,
            name = "Whisper Base",
            description = "Multilingual int8 · balanced accuracy, speed, and memory use.",
            sizeLabel = "~161 MB download",
        ),
        whisper(
            prefix = "small",
            tier = VoiceModelTier.HIGH,
            name = "Whisper Small",
            description = "Multilingual int8 · highest accuracy of these tiers. Recommended for high-end devices.",
            sizeLabel = "~375 MB download",
            recommended = true,
        ),
    )

    val ttsModels = listOf(
        kokoro(
            id = "kokoro_v10_int8",
            repository = "kokoro-int8-multi-lang-v1_0",
            tier = VoiceModelTier.LOW,
            name = "Kokoro v1.0 int8",
            description = "English + Chinese · 53 speakers · smallest download and lowest memory use.",
            sizeLabel = "~157 MB download",
            modelFile = "model.int8.onnx",
        ),
        kokoro(
            id = "kokoro_v11_int8",
            repository = "kokoro-int8-multi-lang-v1_1",
            tier = VoiceModelTier.MID,
            name = "Kokoro v1.1 int8",
            description = "English + Chinese · 103 speakers · newer voices with quantized weights.",
            sizeLabel = "~183 MB download",
            modelFile = "model.int8.onnx",
        ),
        kokoro(
            id = "kokoro_v11_full",
            repository = "kokoro-multi-lang-v1_1",
            tier = VoiceModelTier.HIGH,
            name = "Kokoro v1.1 full",
            description = "English + Chinese · 103 speakers · full-precision weights. Recommended for high-end devices.",
            sizeLabel = "~394 MB download",
            modelFile = "model.onnx",
            recommended = true,
        ),
    )

    val allModels = sttModels + ttsModels

    fun byId(id: String?): VoiceModelOption? = allModels.firstOrNull { it.id == id }

    fun sttById(id: String?): VoiceModelOption? = sttModels.firstOrNull { it.id == id }

    fun ttsById(id: String?): VoiceModelOption? = ttsModels.firstOrNull { it.id == id }

    fun localeForLanguage(language: String): Locale {
        val tag = when (language.trim().lowercase()) {
            "german" -> "de"
            "english" -> "en"
            "french" -> "fr"
            "spanish" -> "es"
            "italian" -> "it"
            "portuguese" -> "pt"
            "dutch" -> "nl"
            "polish" -> "pl"
            "turkish" -> "tr"
            "russian" -> "ru"
            "arabic" -> "ar"
            "hindi" -> "hi"
            "chinese" -> "zh"
            "japanese" -> "ja"
            "korean" -> "ko"
            else -> return Locale.getDefault()
        }
        return Locale.forLanguageTag(tag)
    }

    fun supportsKokoro(locale: Locale): Boolean =
        locale.language == "en" || locale.language == "zh"
}
