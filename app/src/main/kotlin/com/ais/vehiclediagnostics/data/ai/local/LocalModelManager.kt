package com.ais.vehiclediagnostics.data.ai.local

import android.app.ActivityManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LocalModelState {
    data object NotDownloaded : LocalModelState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : LocalModelState {
        val fraction: Float get() =
            if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    }
    data object Verifying : LocalModelState
    data object Ready : LocalModelState
    data class Failed(val message: String) : LocalModelState
}

/**
 * Owns the on-device model file: download on user tap only, resumable
 * (Range into a .part file), free-space check, SHA-256 integrity check,
 * atomic rename, delete. Stored in app-private filesDir/models — deleted
 * on uninstall, excluded from backup by the app's backup rules.
 */
@Singleton
class LocalModelManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    // Separate client: the app client has a 60s read timeout, wrong for
    // a 328 MiB download on a slow connection.
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val modelDir: File get() = File(context.filesDir, "models").apply { mkdirs() }
    val modelFile: File get() = File(modelDir, LocalAiSpec.MODEL_FILE)
    private val partFile: File get() = File(modelDir, LocalAiSpec.MODEL_FILE + ".part")

    private val _state = MutableStateFlow<LocalModelState>(
        if (isInstalled()) LocalModelState.Ready else LocalModelState.NotDownloaded
    )
    val state: StateFlow<LocalModelState> = _state.asStateFlow()

    fun isInstalled(): Boolean =
        modelFile.isFile && modelFile.length() == LocalAiSpec.MODEL_SIZE_BYTES

    /** Bytes already on disk from an interrupted download (resumable). */
    fun partialBytes(): Long = if (partFile.isFile) partFile.length() else 0L

    fun totalRamBytes(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.totalMem
    }

    fun deviceMeetsRamGate(): Boolean = totalRamBytes() >= LocalAiSpec.MIN_TOTAL_RAM_BYTES

    fun availableStorageBytes(): Long = modelDir.usableSpace

    /** Need room for the finished file plus the .part during download. */
    fun hasStorageForDownload(): Boolean {
        val remaining = (LocalAiSpec.MODEL_SIZE_BYTES - partialBytes()).coerceAtLeast(0)
        return availableStorageBytes() >= remaining + LocalAiSpec.MODEL_SIZE_BYTES / 4
    }

    fun startDownload() {
        if (downloadJob?.isActive == true || isInstalled()) return
        if (!hasStorageForDownload()) {
            _state.value = LocalModelState.Failed(
                "Not enough free storage. ORION local needs about " +
                    "${LocalAiSpec.MODEL_SIZE_BYTES / (1024 * 1024)} MB free."
            )
            return
        }
        downloadJob = scope.launch { download() }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        // Keep the .part file: next tap resumes where this stopped.
        _state.value = if (isInstalled()) LocalModelState.Ready
        else LocalModelState.NotDownloaded
    }

    fun deleteModel() {
        cancelDownload()
        runCatching { modelFile.delete() }
        runCatching { partFile.delete() }
        _state.value = LocalModelState.NotDownloaded
    }

    private suspend fun download() {
        try {
            var existing = partialBytes()
            if (existing >= LocalAiSpec.MODEL_SIZE_BYTES) {
                // Complete .part from a crash before rename: verify it.
                verifyAndInstall()
                return
            }
            val request = Request.Builder()
                .url(LocalAiSpec.MODEL_URL)
                .apply { if (existing > 0) header("Range", "bytes=$existing-") }
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 416) { // range past end: restart clean
                    partFile.delete(); existing = 0
                    throw IllegalStateException("Download restarted — tap download again.")
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("Download failed (HTTP ${response.code}).")
                }
                // Server ignored Range: start over instead of appending garbage.
                val append = existing > 0 && response.code == 206
                if (!append) existing = 0
                val body = response.body ?: throw IllegalStateException("Empty download.")
                _state.value = LocalModelState.Downloading(existing, LocalAiSpec.MODEL_SIZE_BYTES)
                body.byteStream().use { input ->
                    FileOutputStream(partFile, append).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = existing
                        var lastReport = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            if (done - lastReport >= 512 * 1024) {
                                lastReport = done
                                _state.value = LocalModelState.Downloading(
                                    done, LocalAiSpec.MODEL_SIZE_BYTES
                                )
                            }
                        }
                        output.flush()
                    }
                }
            }
            verifyAndInstall()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            _state.value = LocalModelState.Failed(
                e.message ?: "Download failed. Partial file kept — tap to resume."
            )
        }
    }

    private suspend fun verifyAndInstall() = withContext(Dispatchers.IO) {
        _state.value = LocalModelState.Verifying
        val file = partFile
        if (!file.isFile || file.length() != LocalAiSpec.MODEL_SIZE_BYTES) {
            _state.value = LocalModelState.Failed(
                "Download incomplete (${file.length()} of ${LocalAiSpec.MODEL_SIZE_BYTES} bytes). Tap to resume."
            )
            return@withContext
        }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        if (hex != LocalAiSpec.MODEL_SHA256) {
            file.delete()
            _state.value = LocalModelState.Failed(
                "Model file failed its integrity check and was deleted. Download it again."
            )
            return@withContext
        }
        if (modelFile.exists()) modelFile.delete()
        if (!file.renameTo(modelFile)) {
            file.copyTo(modelFile, overwrite = true)
            file.delete()
        }
        _state.value = LocalModelState.Ready
    }
}
