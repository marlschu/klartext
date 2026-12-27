package dev.marlschu.klartext

data class ModelOption(
    val id: String,
    val name: String,
    val description: String,
    val sizeLabel: String,
    val url: String,
    val backend: String,
    val recommended: Boolean = false,
)

object ModelCatalog {
    val models = listOf(
        ModelOption(
            id = "gemma4_e4b_gpu",
            name = "Gemma 4 E4B GPU",
            description = "Best quality and GPU acceleration for capable devices. Recommended for high-end phones.",
            sizeLabel = "~3.4 GB",
            url = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it-gpu.litertlm",
            backend = "GPU",
            recommended = true,
        ),
        ModelOption(
            id = "gemma4_e4b_cpu",
            name = "Gemma 4 E4B CPU",
            description = "Best-quality fallback when GPU inference is unavailable.",
            sizeLabel = "~3.7 GB",
            url = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
            backend = "CPU",
        ),
        ModelOption(
            id = "gemma4_e2b_gpu",
            name = "Gemma 4 E2B GPU",
            description = "Lightweight GPU model with lower memory use and quicker responses.",
            sizeLabel = "~2.4 GB",
            url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it-gpu.litertlm",
            backend = "GPU",
        ),
        ModelOption(
            id = "gemma4_e2b_cpu",
            name = "Gemma 4 E2B CPU",
            description = "Lower-memory CPU fallback with quicker responses.",
            sizeLabel = "~2.6 GB",
            url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
            backend = "CPU",
        ),
    )

    val default: ModelOption = models.first()

    fun byId(id: String?): ModelOption? = models.firstOrNull { it.id == id }
}
