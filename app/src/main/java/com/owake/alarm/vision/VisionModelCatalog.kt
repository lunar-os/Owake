package com.owake.alarm.vision

data class VisionModelSpec(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val fileName: String,
    val downloadUrl: String,
    val approximateSizeBytes: Long,
    val recommended: Boolean = false,
)

object VisionModelCatalog {

    val FAST_VLM = VisionModelSpec(
        id = "fastvlm-0.5b",
        displayName = "FastVLM 0.5B",
        subtitle = "Fast & compact (~1.1 GB)",
        fileName = "FastVLM-0.5B.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/FastVLM-0.5B/resolve/main/FastVLM-0.5B.litertlm",
        approximateSizeBytes = 1_156_300_000L,
        recommended = true,
    )

    val GEMMA_4_E2B = VisionModelSpec(
        id = "gemma-4-e2b",
        displayName = "Gemma 4 E2B",
        subtitle = "Higher accuracy (~2.4 GB)",
        fileName = "gemma-4-E2B-it.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
        approximateSizeBytes = 2_481_800_000L,
        recommended = false,
    )

    val ALL: List<VisionModelSpec> = listOf(FAST_VLM, GEMMA_4_E2B)

    fun byId(id: String): VisionModelSpec = ALL.firstOrNull { it.id == id } ?: FAST_VLM
}
