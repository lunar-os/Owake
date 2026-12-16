package com.owake.alarm.vision

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.MissionType
import com.owake.alarm.data.VisionVerdict
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors

sealed interface VisionEngineStatus {
    data object Idle : VisionEngineStatus
    data class Warming(val modelName: String) : VisionEngineStatus
    data class Ready(val modelName: String, val backendLabel: String, val loadMs: Long) : VisionEngineStatus
    data class Error(val message: String) : VisionEngineStatus
}

/**
 * Single-threaded lifecycle wrapper around LiteRT-LM for on-device multimodal verification.
 *
 * Lifecycle rule:
 * - Never loaded on cold start.
 * - Pre-warmed in background when an alarm requiring MAKE_BED / SCAN_ITEM starts ringing.
 * - Unloaded (`close()`) immediately once the alarm is dismissed to release 100% of RAM.
 */
class LocalVisionEngine(
    private val context: Context,
    private val downloadManager: ModelDownloadManager,
) {
    companion object {
        private const val TAG = "OwakeVisionEngine"
        private const val MAX_IMAGE_DIM = 448
        private const val MAX_OUTPUT_TOKENS = 22
        private const val MAX_NUM_TOKENS = 768
    }

    private val inferenceDispatcher = Executors.newSingleThreadExecutor { r ->
        Thread(r, "owake-litertlm").apply { priority = Thread.NORM_PRIORITY }
    }.asCoroutineDispatcher()

    private val scope = CoroutineScope(SupervisorJob() + inferenceDispatcher)

    private var engine: Engine? = null
    private var loadedModelPath: String? = null
    private var loadedBackendLabel: String = "CPU"

    private val _status = MutableStateFlow<VisionEngineStatus>(VisionEngineStatus.Idle)
    val status: StateFlow<VisionEngineStatus> = _status.asStateFlow()

    fun preWarmAsync(modelId: String, preferGpu: Boolean = true) {
        scope.launch {
            ensureInitializedInternal(modelId, preferGpu)
        }
    }

    fun unloadAsync() {
        scope.launch {
            unloadInternal()
        }
    }

    suspend fun verifyMissionImage(
        bitmap: Bitmap,
        missionType: MissionType,
        targetItemName: String?,
        modelId: String,
        preferGpu: Boolean = true,
    ): VisionVerdict = withContext(inferenceDispatcher) {
        val startTotal = SystemClock.elapsedRealtime()
        val eng = ensureInitializedInternal(modelId, preferGpu)
            ?: return@withContext VisionVerdict(
                passed = false,
                reason = "On-device vision model not downloaded yet. Open Settings → Vision Model.",
                rawOutput = "",
                latencyMs = SystemClock.elapsedRealtime() - startTotal,
            )

        val jpegBytes = encodeDownscaledJpeg(bitmap, MAX_IMAGE_DIM)
        val prompt = when (missionType) {
            MissionType.MAKE_BED -> buildMakeBedPrompt()
            MissionType.SCAN_ITEM -> buildScanItemPrompt(targetItemName ?: "household object")
            MissionType.QR_CODE -> buildScanItemPrompt("QR code")
        }

        val inferStart = SystemClock.elapsedRealtime()
        try {
            val conversationConfig = ConversationConfig(
                samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                maxOutputToken = MAX_OUTPUT_TOKENS,
                thinkingConfig = ThinkingConfig(enableThinking = false),
                extraContext = mapOf("enable_thinking" to false),
            )

            val rawResponse = eng.createConversation(conversationConfig).use { conversation ->
                val message = conversation.sendMessage(
                    Contents.of(
                        Content.ImageBytes(jpegBytes),
                        Content.Text(prompt),
                    ),
                )
                message.toString()
            }

            val inferMs = SystemClock.elapsedRealtime() - inferStart
            Log.i(TAG, "Vision check [$missionType/${targetItemName ?: "bed"}] in ${inferMs}ms -> $rawResponse")
            MissionLogic.parseVisionVerdict(rawResponse, latencyMs = inferMs)
        } catch (t: Throwable) {
            Log.e(TAG, "Inference failed", t)
            VisionVerdict(
                passed = false,
                reason = "Vision check error: ${t.message?.take(60) ?: "Try again"}",
                rawOutput = t.stackTraceToString().take(200),
                latencyMs = SystemClock.elapsedRealtime() - inferStart,
            )
        }
    }

    private fun ensureInitializedInternal(modelId: String, preferGpu: Boolean): Engine? {
        val modelFile: File = downloadManager.getReadyModelFile(modelId) ?: run {
            _status.value = VisionEngineStatus.Error("No vision model downloaded")
            return null
        }

        if (engine != null && loadedModelPath == modelFile.absolutePath) {
            return engine
        }

        unloadInternal()
        val spec = VisionModelCatalog.ALL.firstOrNull { it.fileName == modelFile.name }
        val displayName = spec?.displayName ?: modelFile.nameWithoutExtension
        _status.value = VisionEngineStatus.Warming(displayName)

        runCatching { Engine.setNativeMinLogSeverity(LogSeverity.ERROR) }

        // Try GPU first when requested (much faster on Dimensity 9500), with automatic CPU fallback
        val attempts: List<Triple<String, Backend, Backend>> = if (preferGpu) {
            listOf(
                Triple("GPU", Backend.GPU(), Backend.GPU()),
                Triple("CPU + GPU Vision", Backend.CPU(threadCount = 4), Backend.GPU()),
                Triple("CPU", Backend.CPU(threadCount = 4), Backend.CPU(threadCount = 4)),
            )
        } else {
            listOf(
                Triple("CPU", Backend.CPU(threadCount = 4), Backend.CPU(threadCount = 4)),
            )
        }

        val cacheDir = File(context.cacheDir, "litertlm_cache").apply { mkdirs() }.absolutePath
        var lastError: Throwable? = null

        for ((label, textBackend, visionBackend) in attempts) {
            val t0 = SystemClock.elapsedRealtime()
            try {
                val cfg = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = textBackend,
                    visionBackend = visionBackend,
                    maxNumTokens = MAX_NUM_TOKENS,
                    maxNumImages = 1,
                    cacheDir = cacheDir,
                )
                val created = Engine(cfg)
                created.initialize()
                val elapsed = SystemClock.elapsedRealtime() - t0
                engine = created
                loadedModelPath = modelFile.absolutePath
                loadedBackendLabel = label
                _status.value = VisionEngineStatus.Ready(displayName, label, elapsed)
                Log.i(TAG, "Loaded $displayName on $label in ${elapsed}ms")
                return created
            } catch (t: Throwable) {
                Log.w(TAG, "Init failed on backend $label for $displayName: ${t.message}")
                lastError = t
            }
        }

        _status.value = VisionEngineStatus.Error(lastError?.message ?: "Failed to initialize vision model")
        return null
    }

    private fun unloadInternal() {
        runCatching { engine?.close() }
        engine = null
        loadedModelPath = null
        _status.value = VisionEngineStatus.Idle
    }

    private fun encodeDownscaledJpeg(source: Bitmap, maxDim: Int): ByteArray {
        val w = source.width
        val h = source.height
        val scale = if (maxOf(w, h) > maxDim) maxDim.toFloat() / maxOf(w, h) else 1f
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        val resized = if (scale < 1f) Bitmap.createScaledBitmap(source, targetW, targetH, true) else source
        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (resized !== source) resized.recycle()
        return out.toByteArray()
    }

    private fun buildScanItemPrompt(itemName: String): String =
        "Look closely at what is actually in this photo. " +
            "Is a $itemName clearly present in this photo? " +
            "Answer with YES or NO as the very first word, followed by a brief 5-10 word description of what you see."

    private fun buildMakeBedPrompt(): String =
        "Look closely at this photo. Is there a bed with a blanket or duvet laid over it? " +
            "Wrinkles, soft folds, or a throw blanket on top are fine. " +
            "Answer NO if there is no bed, or if the bed is messy with crumpled blankets or clutter piled on it. " +
            "Answer YES or NO as the very first word, followed by a brief 5-10 word description."
}
