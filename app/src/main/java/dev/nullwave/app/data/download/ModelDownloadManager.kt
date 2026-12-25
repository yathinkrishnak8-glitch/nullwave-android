package dev.nullwave.app.data.download

import android.os.StatFs
import dev.nullwave.app.data.model.ModelArtifact
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.data.model.ModelSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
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
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class DownloadStatus {
    IDLE,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    INSTALLED,
    ERROR
}

data class ModelDownloadState(
    val modelId: String,
    val status: DownloadStatus = DownloadStatus.IDLE,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

fun interface StorageInspector {
    fun availableBytes(directory: File): Long
}

class AndroidStorageInspector : StorageInspector {
    override fun availableBytes(directory: File): Long {
        if (!directory.exists()) directory.mkdirs()
        return try {
            StatFs(directory.absolutePath).availableBytes
        } catch (_: Exception) {
            Long.MAX_VALUE
        }
    }
}

class ModelDownloadManager(
    private val modelsDir: File,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val storageInspector: StorageInspector = AndroidStorageInspector(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val catalog: List<ModelSpec> = ModelCatalog.allModels,
    private val safetyHeadroomBytes: Long = 150L * 1024L * 1024L
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _states = MutableStateFlow<Map<String, ModelDownloadState>>(emptyMap())
    val states: StateFlow<Map<String, ModelDownloadState>> = _states.asStateFlow()

    init {
        if (!modelsDir.exists()) modelsDir.mkdirs()
        refreshAllStates()
    }

    fun refreshAllStates() {
        val next = catalog.associate { spec ->
            spec.id to computeInitialState(spec)
        }
        _states.value = next
    }

    fun isModelInstalled(modelId: String): Boolean {
        val spec = catalog.firstOrNull { it.id == modelId } ?: return false
        if (!spec.canDownload) return false
        return spec.artifacts.all { finalFile(spec.id, it).exists() && finalFile(spec.id, it).length() == it.sizeBytes }
    }

    fun getPrimaryArtifactFile(modelId: String): File? {
        val spec = catalog.firstOrNull { it.id == modelId } ?: return null
        val first = spec.artifacts.firstOrNull() ?: return null
        val file = finalFile(spec.id, first)
        return if (file.exists()) file else null
    }

    fun getPrimaryArtifactFileName(modelId: String): String? =
        catalog.firstOrNull { it.id == modelId }?.artifacts?.firstOrNull()?.fileName

    fun startOrResume(modelId: String) {
        val spec = catalog.firstOrNull { it.id == modelId } ?: return
        if (!spec.canDownload) {
            updateState(modelId) {
                it.copy(
                    status = DownloadStatus.ERROR,
                    errorMessage = "Experimental models cannot be downloaded in this release."
                )
            }
            return
        }
        if (activeJobs[modelId]?.isActive == true) return

        val job = scope.launch {
            runDownload(spec)
        }
        activeJobs[modelId] = job
    }

    fun pause(modelId: String) {
        activeJobs.remove(modelId)?.cancel()
        val spec = catalog.firstOrNull { it.id == modelId } ?: return
        val existingBytes = currentBytesOnDisk(spec)
        updateState(modelId) {
            it.copy(
                status = if (existingBytes > 0L) DownloadStatus.PAUSED else DownloadStatus.IDLE,
                downloadedBytes = existingBytes,
                totalBytes = spec.totalSizeBytes,
                errorMessage = null
            )
        }
    }

    fun retry(modelId: String) {
        pause(modelId)
        startOrResume(modelId)
    }

    fun delete(modelId: String) {
        activeJobs.remove(modelId)?.cancel()
        val spec = catalog.firstOrNull { it.id == modelId } ?: return
        val dir = modelFolder(spec.id)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        updateState(modelId) {
            ModelDownloadState(
                modelId = modelId,
                status = DownloadStatus.IDLE,
                downloadedBytes = 0L,
                totalBytes = spec.totalSizeBytes,
                errorMessage = null
            )
        }
    }

    /**
     * Copies (or moves when deleteAfterExport=true) the verified primary artifact
     * to a user-selected SAF destination (e.g., Downloads).
     */
    suspend fun exportPrimaryArtifact(
        modelId: String,
        outputStream: OutputStream,
        deleteAfterExport: Boolean = false
    ): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            val file = getPrimaryArtifactFile(modelId)
                ?: error("Model is not installed yet.")
            FileInputStream(file).use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    outputStream.write(buf, 0, read)
                }
                outputStream.flush()
            }
            if (deleteAfterExport) {
                delete(modelId)
            }
        }
    }

    /**
     * Imports a user-selected local model file (e.g., from Downloads), verifies its SHA-256
     * checksum against the pinned ModelCatalog entry, and installs it without re-downloading.
     */
    suspend fun importPrimaryArtifact(
        modelId: String,
        inputStream: InputStream
    ): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            val spec = catalog.firstOrNull { it.id == modelId }
                ?: error("Unknown model.")
            require(spec.canDownload) { "Experimental models cannot be imported in this release." }
            val artifact = spec.artifacts.firstOrNull()
                ?: error("Model has no downloadable artifact.")

            val dir = modelFolder(spec.id)
            if (!dir.exists()) dir.mkdirs()

            val freeBytes = storageInspector.availableBytes(dir)
            if (freeBytes < artifact.sizeBytes + safetyHeadroomBytes) {
                error("Not enough free storage to import ${artifact.fileName}.")
            }

            updateState(spec.id) {
                it.copy(
                    status = DownloadStatus.VERIFYING,
                    downloadedBytes = 0L,
                    totalBytes = spec.totalSizeBytes,
                    errorMessage = null
                )
            }

            val part = partFile(spec.id, artifact)
            val digest = MessageDigest.getInstance("SHA-256")
            var copied = 0L
            FileOutputStream(part, false).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = inputStream.read(buf)
                    if (read == -1) break
                    out.write(buf, 0, read)
                    digest.update(buf, 0, read)
                    copied += read
                }
                out.flush()
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(artifact.sha256, ignoreCase = true)) {
                part.delete()
                val msg = "Checksum mismatch — file does not match pinned ${spec.displayName}."
                updateState(spec.id) {
                    it.copy(status = DownloadStatus.ERROR, downloadedBytes = 0L, errorMessage = msg)
                }
                error(msg)
            }

            val target = finalFile(spec.id, artifact)
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.delete()
                error("Could not finalize imported model file.")
            }

            refreshAllStates()
        }
    }

    suspend fun downloadBlockingForTest(modelId: String) {
        val spec = catalog.firstOrNull { it.id == modelId } ?: return
        runDownload(spec)
    }

    private suspend fun runDownload(spec: ModelSpec) {
        val dir = modelFolder(spec.id)
        if (!dir.exists()) dir.mkdirs()

        val alreadyBytes = currentBytesOnDisk(spec)
        val remainingNeeded = (spec.totalSizeBytes - alreadyBytes).coerceAtLeast(0L)
        val freeBytes = storageInspector.availableBytes(dir)

        if (freeBytes < remainingNeeded + safetyHeadroomBytes) {
            val needMb = (remainingNeeded + safetyHeadroomBytes) / (1024 * 1024)
            val freeMb = freeBytes / (1024 * 1024)
            updateState(spec.id) {
                it.copy(
                    status = DownloadStatus.ERROR,
                    downloadedBytes = alreadyBytes,
                    totalBytes = spec.totalSizeBytes,
                    errorMessage = "Not enough free storage. Need ${needMb} MB free, only ${freeMb} MB available."
                )
            }
            return
        }

        updateState(spec.id) {
            it.copy(
                status = DownloadStatus.DOWNLOADING,
                downloadedBytes = alreadyBytes,
                totalBytes = spec.totalSizeBytes,
                errorMessage = null
            )
        }

        try {
            var completedArtifactsBytes = 0L
            for (artifact in spec.artifacts) {
                val target = finalFile(spec.id, artifact)
                if (target.exists() && target.length() == artifact.sizeBytes) {
                    completedArtifactsBytes += artifact.sizeBytes
                    continue
                }

                val part = partFile(spec.id, artifact)
                var resumeFrom = if (part.exists()) part.length() else 0L
                if (resumeFrom > artifact.sizeBytes) {
                    part.delete()
                    resumeFrom = 0L
                }

                val requestBuilder = Request.Builder().url(artifact.url)
                if (resumeFrom > 0L) {
                    requestBuilder.header("Range", "bytes=$resumeFrom-")
                }

                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        throw IllegalStateException("Server returned HTTP ${response.code}")
                    }
                    val append = response.code == 206 && resumeFrom > 0L
                    if (!append) {
                        resumeFrom = 0L
                    }

                    val body = response.body ?: throw IllegalStateException("Empty response body")
                    var written = resumeFrom
                    val buffer = ByteArray(64 * 1024)
                    var lastEmit = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(part, append).use { output ->
                            while (true) {
                                if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                                    throw CancellationException("Download paused")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                written += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit > 120L || written == artifact.sizeBytes) {
                                    lastEmit = now
                                    val totalSoFar = completedArtifactsBytes + written
                                    updateState(spec.id) {
                                        it.copy(
                                            status = DownloadStatus.DOWNLOADING,
                                            downloadedBytes = totalSoFar,
                                            totalBytes = spec.totalSizeBytes,
                                            errorMessage = null
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                }

                updateState(spec.id) {
                    it.copy(
                        status = DownloadStatus.VERIFYING,
                        downloadedBytes = completedArtifactsBytes + part.length(),
                        totalBytes = spec.totalSizeBytes,
                        errorMessage = null
                    )
                }

                val actualSha = computeSha256(part)
                if (!actualSha.equals(artifact.sha256, ignoreCase = true)) {
                    part.delete()
                    throw IllegalStateException(
                        "Checksum mismatch for ${artifact.fileName}. File was removed for safety — tap Retry."
                    )
                }

                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    throw IllegalStateException("Could not finalize ${artifact.fileName}.")
                }
                completedArtifactsBytes += artifact.sizeBytes
            }

            updateState(spec.id) {
                ModelDownloadState(
                    modelId = spec.id,
                    status = DownloadStatus.INSTALLED,
                    downloadedBytes = spec.totalSizeBytes,
                    totalBytes = spec.totalSizeBytes,
                    errorMessage = null
                )
            }
        } catch (ce: CancellationException) {
            val current = currentBytesOnDisk(spec)
            updateState(spec.id) {
                it.copy(
                    status = if (current > 0L) DownloadStatus.PAUSED else DownloadStatus.IDLE,
                    downloadedBytes = current,
                    totalBytes = spec.totalSizeBytes
                )
            }
            throw ce
        } catch (e: Exception) {
            val current = currentBytesOnDisk(spec)
            updateState(spec.id) {
                it.copy(
                    status = DownloadStatus.ERROR,
                    downloadedBytes = current,
                    totalBytes = spec.totalSizeBytes,
                    errorMessage = e.message ?: "Download failed. Check your connection and retry."
                )
            }
        } finally {
            activeJobs.remove(spec.id)
        }
    }

    private fun computeInitialState(spec: ModelSpec): ModelDownloadState {
        if (!spec.canDownload) {
            return ModelDownloadState(
                modelId = spec.id,
                status = DownloadStatus.IDLE,
                downloadedBytes = 0L,
                totalBytes = spec.totalSizeBytes
            )
        }
        val allInstalled = spec.artifacts.all {
            val f = finalFile(spec.id, it)
            f.exists() && f.length() == it.sizeBytes
        }
        if (allInstalled) {
            return ModelDownloadState(
                modelId = spec.id,
                status = DownloadStatus.INSTALLED,
                downloadedBytes = spec.totalSizeBytes,
                totalBytes = spec.totalSizeBytes
            )
        }
        val partial = currentBytesOnDisk(spec)
        return ModelDownloadState(
            modelId = spec.id,
            status = if (partial > 0L) DownloadStatus.PAUSED else DownloadStatus.IDLE,
            downloadedBytes = partial,
            totalBytes = spec.totalSizeBytes
        )
    }

    private fun currentBytesOnDisk(spec: ModelSpec): Long {
        return spec.artifacts.sumOf { artifact ->
            val target = finalFile(spec.id, artifact)
            val part = partFile(spec.id, artifact)
            when {
                target.exists() -> target.length()
                part.exists() -> part.length()
                else -> 0L
            }
        }
    }

    private fun modelFolder(modelId: String): File = File(modelsDir, modelId)
    private fun finalFile(modelId: String, artifact: ModelArtifact): File = File(modelFolder(modelId), artifact.fileName)
    private fun partFile(modelId: String, artifact: ModelArtifact): File = File(modelFolder(modelId), "${artifact.fileName}.part")

    private fun updateState(modelId: String, transform: (ModelDownloadState) -> ModelDownloadState) {
        _states.update { current ->
            val existing = current[modelId] ?: ModelDownloadState(modelId = modelId)
            current + (modelId to transform(existing))
        }
    }

    companion object {
        fun computeSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            return if (mb >= 1024.0) {
                "%.2f GB".format(mb / 1024.0)
            } else if (mb >= 1.0) {
                "%.1f MB".format(mb)
            } else {
                "%.0f KB".format(bytes.toDouble() / 1024.0)
            }
        }

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
