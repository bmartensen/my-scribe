package com.martensening.my_scribe.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

sealed interface ModelStatus {
    data object NotInstalled : ModelStatus
    data class Downloading(val progress: Float) : ModelStatus
    data object Installed : ModelStatus
    data class Failed(val error: Throwable) : ModelStatus
}

class DownloadFailedException(cause: Throwable? = null) : IOException("Download failed", cause)
class ModelChecksumException : IOException("Downloaded model is damaged")
class NotEnoughSpaceException : IOException("Not enough storage")

/**
 * Downloads, verifies and deletes models in the app's private storage. Downloads run in the
 * application scope, so they continue when the screen that started them closes, and an interrupted
 * download resumes where it stopped.
 */
class ModelManager(filesDir: File, private val scope: CoroutineScope) {
    private val directory = File(filesDir, "models")
    private val downloads = mutableMapOf<WhisperModel, Deferred<File>>()

    private val _status = MutableStateFlow(WhisperModel.entries.associateWith { initialStatus(it) })
    val status: StateFlow<Map<WhisperModel, ModelStatus>> = _status.asStateFlow()

    fun file(model: WhisperModel) = File(directory, model.fileName)

    fun isInstalled(model: WhisperModel) = file(model).length() == model.sizeBytes

    /** Starts the download unless it runs already. */
    fun download(model: WhisperModel): Deferred<File> = synchronized(downloads) {
        downloads[model]?.takeIf { it.isActive }?.let { return it }
        scope.async(Dispatchers.IO) {
            try {
                if (!isInstalled(model)) fetch(model)
                setStatus(model, ModelStatus.Installed)
                file(model)
            } catch (failure: Exception) {
                setStatus(model, if (failure is kotlinx.coroutines.CancellationException) initialStatus(model) else ModelStatus.Failed(failure))
                throw failure
            }
        }.also { downloads[model] = it }
    }

    /** The model file, downloaded first when missing; [onProgress] reports the download 0..1. */
    suspend fun ensure(model: WhisperModel, onProgress: (Float) -> Unit): File {
        if (isInstalled(model)) return file(model)
        val download = download(model)
        return coroutineScope {
            val progress = launch {
                status.collect { (it[model] as? ModelStatus.Downloading)?.let { state -> onProgress(state.progress) } }
            }
            try {
                download.await()
            } finally {
                progress.cancel()
            }
        }
    }

    fun delete(model: WhisperModel) {
        synchronized(downloads) { downloads.remove(model)?.cancel() }
        file(model).delete()
        partFile(model).delete()
        setStatus(model, ModelStatus.NotInstalled)
    }

    private suspend fun fetch(model: WhisperModel) {
        directory.mkdirs()
        val part = partFile(model)
        if (part.length() > model.sizeBytes) part.delete()
        var existing = part.length()
        if (directory.usableSpace < model.sizeBytes - existing + RESERVE_BYTES) throw NotEnoughSpaceException()
        setStatus(model, ModelStatus.Downloading(existing.toFloat() / model.sizeBytes))

        val digest = MessageDigest.getInstance("SHA-256")
        val connection = try {
            (URL(model.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
            }
        } catch (failure: IOException) {
            throw DownloadFailedException(failure)
        }
        try {
            val code = try { connection.responseCode } catch (failure: IOException) { throw DownloadFailedException(failure) }
            when {
                code == HttpURLConnection.HTTP_PARTIAL && existing > 0 -> part.inputStream().use { digest.update(it) }
                code == HttpURLConnection.HTTP_OK -> existing = 0
                else -> throw DownloadFailedException(IOException("HTTP $code"))
            }
            val buffer = ByteArray(256 * 1024)
            var received = existing
            var reported = -1
            try {
                connection.inputStream.use { input ->
                    FileOutputStream(part, existing > 0).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            received += count
                            val permille = (received * 1000 / model.sizeBytes).toInt()
                            if (permille != reported) {
                                reported = permille
                                setStatus(model, ModelStatus.Downloading(permille / 1000f))
                            }
                        }
                    }
                }
            } catch (failure: IOException) {
                throw DownloadFailedException(failure)
            }
        } finally {
            connection.disconnect()
        }
        if (part.length() != model.sizeBytes || digest.digest().toHex() != model.sha256) {
            part.delete()
            throw ModelChecksumException()
        }
        if (!part.renameTo(file(model))) throw DownloadFailedException()
    }

    private fun partFile(model: WhisperModel) = File(directory, model.fileName + ".part")

    private fun initialStatus(model: WhisperModel): ModelStatus =
        if (isInstalled(model)) ModelStatus.Installed else ModelStatus.NotInstalled

    private fun setStatus(model: WhisperModel, status: ModelStatus) = _status.update { it + (model to status) }

    private companion object {
        /** Kept free beyond the model, so the phone does not run out of storage. */
        const val RESERVE_BYTES = 200L * 1024 * 1024

        fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

        fun MessageDigest.update(input: java.io.InputStream) {
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                update(buffer, 0, count)
            }
        }
    }
}
