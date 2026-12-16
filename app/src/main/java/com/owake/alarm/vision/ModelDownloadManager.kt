package com.owake.alarm.vision

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface ModelDownloadState {
    data object NotDownloaded : ModelDownloadState
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val bytesPerSecond: Long,
    ) : ModelDownloadState {
        val progress: Float
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    }

    data class Ready(val sizeBytes: Long) : ModelDownloadState
    data class Failed(val message: String) : ModelDownloadState
}

class ModelDownloadManager(private val context: Context) {

    companion object {
        private const val TAG = "OwakeModelDownload"
        private const val DIR_NAME = "vision_models"
        private const val MIN_VALID_BYTES = 50_000_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()

    private val _states = MutableStateFlow<Map<String, ModelDownloadState>>(emptyMap())
    val states: StateFlow<Map<String, ModelDownloadState>> = _states.asStateFlow()

    init {
        refreshStates()
    }

    fun modelsDir(): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun modelFile(spec: VisionModelSpec): File = File(modelsDir(), spec.fileName)

    fun getReadyModelFile(modelId: String): File? {
        val preferred = VisionModelCatalog.byId(modelId)
        val f = modelFile(preferred)
        if (f.exists() && f.length() >= MIN_VALID_BYTES) return f
        // Fallback to any ready model if the preferred one isn't downloaded yet
        return VisionModelCatalog.ALL
            .map { modelFile(it) }
            .firstOrNull { it.exists() && it.length() >= MIN_VALID_BYTES }
    }

    fun hasAnyReadyModel(): Boolean = VisionModelCatalog.ALL.any {
        val f = modelFile(it)
        f.exists() && f.length() >= MIN_VALID_BYTES
    }

    fun refreshStates() {
        val map = VisionModelCatalog.ALL.associate { spec ->
            val current = _states.value[spec.id]
            val f = modelFile(spec)
            val state = when {
                activeJobs[spec.id]?.isActive == true && current is ModelDownloadState.Downloading -> current
                f.exists() && f.length() >= MIN_VALID_BYTES -> ModelDownloadState.Ready(f.length())
                else -> ModelDownloadState.NotDownloaded
            }
            spec.id to state
        }
        _states.value = map
    }

    fun startDownload(modelId: String) {
        val spec = VisionModelCatalog.byId(modelId)
        if (activeJobs[spec.id]?.isActive == true) return

        val finalFile = modelFile(spec)
        if (finalFile.exists() && finalFile.length() >= MIN_VALID_BYTES) {
            setState(spec.id, ModelDownloadState.Ready(finalFile.length()))
            return
        }

        activeJobs[spec.id] = scope.launch {
            val partFile = File(modelsDir(), "${spec.fileName}.part")
            var conn: HttpURLConnection? = null
            try {
                val existingBytes = if (partFile.exists()) partFile.length() else 0L
                setState(
                    spec.id,
                    ModelDownloadState.Downloading(
                        bytesDownloaded = existingBytes,
                        totalBytes = spec.approximateSizeBytes,
                        bytesPerSecond = 0L,
                    ),
                )

                conn = openFollowingRedirects(spec.downloadUrl, existingBytes)
                val code = conn.responseCode
                val resuming = code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L
                if (code != HttpURLConnection.HTTP_OK && !resuming) {
                    throw IllegalStateException("Download failed (HTTP $code)")
                }

                val contentLen = conn.contentLengthLong
                val totalBytes = when {
                    resuming && contentLen > 0L -> existingBytes + contentLen
                    contentLen > 0L -> contentLen
                    else -> spec.approximateSizeBytes
                }

                var downloaded = if (resuming) existingBytes else 0L
                val buffer = ByteArray(128 * 1024)
                var lastReportMs = System.currentTimeMillis()
                var lastReportBytes = downloaded

                conn.inputStream.use { input ->
                    FileOutputStream(partFile, resuming).use { out ->
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 250L) {
                                val dtSec = ((now - lastReportMs) / 1000.0).coerceAtLeast(0.05)
                                val speed = ((downloaded - lastReportBytes) / dtSec).toLong()
                                setState(spec.id, ModelDownloadState.Downloading(downloaded, totalBytes, speed))
                                lastReportMs = now
                                lastReportBytes = downloaded
                            }
                        }
                        out.flush()
                    }
                }

                if (!isActive) throw CancellationException()
                if (partFile.length() < MIN_VALID_BYTES) {
                    throw IllegalStateException("Incomplete model file (${partFile.length()} bytes)")
                }
                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                Log.i(TAG, "Downloaded ${spec.displayName} (${finalFile.length()} bytes)")
                setState(spec.id, ModelDownloadState.Ready(finalFile.length()))
            } catch (ce: CancellationException) {
                Log.i(TAG, "Download cancelled for ${spec.id}")
                setState(spec.id, ModelDownloadState.NotDownloaded)
                throw ce
            } catch (t: Throwable) {
                Log.e(TAG, "Download error for ${spec.id}", t)
                setState(spec.id, ModelDownloadState.Failed(t.message ?: "Network error"))
            } finally {
                conn?.disconnect()
                activeJobs.remove(spec.id)
            }
        }
    }

    fun cancelDownload(modelId: String) {
        activeJobs.remove(modelId)?.cancel()
        setState(modelId, ModelDownloadState.NotDownloaded)
    }

    fun deleteModel(modelId: String) {
        cancelDownload(modelId)
        val spec = VisionModelCatalog.byId(modelId)
        modelFile(spec).delete()
        File(modelsDir(), "${spec.fileName}.part").delete()
        setState(spec.id, ModelDownloadState.NotDownloaded)
    }

    private fun openFollowingRedirects(urlStr: String, rangeStart: Long): HttpURLConnection {
        var current = urlStr
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "OwakeAndroid/1.0")
                if (rangeStart > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStart-")
                }
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val loc = conn.getHeaderField("Location") ?: return conn
                conn.disconnect()
                current = if (loc.startsWith("http")) loc else URL(URL(current), loc).toString()
            } else {
                return conn
            }
        }
        error("Too many redirects while downloading model")
    }

    private fun setState(id: String, state: ModelDownloadState) {
        _states.update { it + (id to state) }
    }
}
